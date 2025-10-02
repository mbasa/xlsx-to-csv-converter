package com.example.xlsxconverter.command;

import com.example.xlsxconverter.service.XlsxToCsvService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;
import picocli.CommandLine;
import picocli.CommandLine.Command;
import picocli.CommandLine.Option;
import picocli.CommandLine.Parameters;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.stream.Stream;

@Component
@Command(name = "xlsx-converter", mixinStandardHelpOptions = true, version = "1.0.0",
        description = "Convert XLSX files to CSV format with large file support")
public class ConverterCommand implements CommandLineRunner, Callable<Integer> {

    @Autowired
    private XlsxToCsvService conversionService;

    @Parameters(index = "0", description = "Input file or directory path")
    private String inputPath;

    @Option(names = {"-o", "--output"}, description = "Output directory (default: same as input)")
    private String outputPath;

    @Option(names = {"-a", "--all-sheets"}, description = "Convert all sheets (creates separate CSV for each)")
    private boolean allSheets;

    @Option(names = {"-r", "--recursive"}, description = "Process directories recursively")
    private boolean recursive;

    @Option(names = {"-v", "--verbose"}, description = "Verbose output")
    private boolean verbose;

    @Override
    public void run(String... args) {
        int exitCode = new CommandLine(this).execute(args);
        System.exit(exitCode);
    }

    @Override
    public Integer call() {
        try {
            Path input = Paths.get(inputPath);
            
            if (!Files.exists(input)) {
                System.err.println("Error: Input path does not exist: " + inputPath);
                return 1;
            }

            Path output = outputPath != null ? Paths.get(outputPath) : 
                         (Files.isDirectory(input) ? input : input.getParent());

            if (!Files.exists(output)) {
                Files.createDirectories(output);
            }

            List<Path> xlsxFiles = collectXlsxFiles(input);

            if (xlsxFiles.isEmpty()) {
                System.out.println("No XLSX files found.");
                return 0;
            }

            System.out.println("Found " + xlsxFiles.size() + " XLSX file(s)");
            int successCount = 0;
            int errorCount = 0;

            for (Path xlsxFile : xlsxFiles) {
                try {
                    long fileSize = Files.size(xlsxFile);
                    boolean isLarge = fileSize > 10_000_000;
                    
                    if (verbose) {
                        String sizeStr = String.format("%.2f MB", fileSize / 1024.0 / 1024.0);
                        String mode = isLarge ? "[STREAMING MODE]" : "[STANDARD MODE]";
                        System.out.println("Processing: " + xlsxFile + " (" + sizeStr + ") " + mode);
                    }

                    Path outputFile;
                    if (allSheets) {
                        conversionService.convertFile(xlsxFile, output, true);
                        outputFile = output;
                    } else {
                        String csvFilename = xlsxFile.getFileName().toString()
                                .replaceAll("\\.(xlsx|xls)$", ".csv");
                        outputFile = output.resolve(csvFilename);
                        conversionService.convertFile(xlsxFile, outputFile, false);
                    }

                    successCount++;
                    if (verbose) {
                        System.out.println("  ✓ Converted to: " + outputFile);
                    }

                } catch (Exception e) {
                    errorCount++;
                    System.err.println("  ✗ Error processing " + xlsxFile + ": " + e.getMessage());
                    if (verbose) {
                        e.printStackTrace();
                    }
                }
            }

            System.out.println("\nConversion complete!");
            System.out.println("Success: " + successCount);
            System.out.println("Errors: " + errorCount);

            return errorCount > 0 ? 1 : 0;

        } catch (Exception e) {
            System.err.println("Fatal error: " + e.getMessage());
            if (verbose) {
                e.printStackTrace();
            }
            return 1;
        }
    }

    private List<Path> collectXlsxFiles(Path path) throws Exception {
        List<Path> xlsxFiles = new ArrayList<>();

        if (Files.isRegularFile(path)) {
            if (isXlsxFile(path)) {
                xlsxFiles.add(path);
            }
        } else if (Files.isDirectory(path)) {
            try (Stream<Path> paths = recursive ? Files.walk(path) : Files.list(path)) {
                paths.filter(Files::isRegularFile)
                     .filter(this::isXlsxFile)
                     .forEach(xlsxFiles::add);
            }
        }

        return xlsxFiles;
    }

    private boolean isXlsxFile(Path path) {
        String filename = path.getFileName().toString().toLowerCase();
        return filename.endsWith(".xlsx") || filename.endsWith(".xls");
    }
}
