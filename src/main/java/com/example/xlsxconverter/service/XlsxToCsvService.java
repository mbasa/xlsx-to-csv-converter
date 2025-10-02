package com.example.xlsxconverter.service;

import com.opencsv.CSVWriter;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.util.IOUtils;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.apache.poi.xssf.usermodel.XSSFComment;
import org.apache.poi.openxml4j.opc.OPCPackage;
import org.apache.poi.xssf.eventusermodel.XSSFReader;
import org.apache.poi.xssf.model.SharedStringsTable;
import org.apache.poi.xssf.eventusermodel.XSSFSheetXMLHandler;
import org.apache.poi.xssf.eventusermodel.XSSFSheetXMLHandler.SheetContentsHandler;
import org.xml.sax.ContentHandler;
import org.xml.sax.InputSource;
import org.xml.sax.XMLReader;
import org.springframework.stereotype.Service;

import javax.xml.parsers.SAXParser;
import javax.xml.parsers.SAXParserFactory;
import java.io.*;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

@Service
public class XlsxToCsvService {
    
    // Configure POI to handle larger datasets
    static {
        // Increase the maximum byte array size to 500MB
        IOUtils.setByteArrayMaxOverride(500_000_000);
    }

    public void convertFile(Path inputPath, Path outputPath, boolean allSheets) throws IOException {
        // Check file size and use streaming API for large files
        long fileSize = Files.size(inputPath);
        boolean useSAX = fileSize > 10_000_000; // Use SAX for files > 10MB
        
        if (useSAX) {
            if (allSheets) {
                convertAllSheetsSAX(inputPath, outputPath);
            } else {
                convertSingleSheetSAX(inputPath, outputPath, 0);
            }
        } else {
            if (allSheets) {
                convertAllSheets(inputPath, outputPath);
            } else {
                convertSingleSheet(inputPath, outputPath, 0);
            }
        }
    }

    private void convertSingleSheet(Path inputPath, Path outputPath, int sheetIndex) throws IOException {
        try (InputStream inputStream = Files.newInputStream(inputPath);
             Workbook workbook = new XSSFWorkbook(inputStream);
             FileWriter fileWriter = new FileWriter(outputPath.toFile());
             CSVWriter csvWriter = new CSVWriter(fileWriter)) {

            Sheet sheet = workbook.getSheetAt(sheetIndex);
            DataFormatter dataFormatter = new DataFormatter();

            for (Row row : sheet) {
                List<String> rowData = new ArrayList<>();
                int lastCell = row.getLastCellNum();
                
                for (int i = 0; i < lastCell; i++) {
                    Cell cell = row.getCell(i);
                    String cellValue = cell != null ? dataFormatter.formatCellValue(cell) : "";
                    rowData.add(cellValue);
                }
                csvWriter.writeNext(rowData.toArray(new String[0]));
            }
        }
    }

    private void convertAllSheets(Path inputPath, Path outputDir) throws IOException {
        try (InputStream inputStream = Files.newInputStream(inputPath);
             Workbook workbook = new XSSFWorkbook(inputStream)) {

            String baseFilename = inputPath.getFileName().toString().replaceAll("\\.(xlsx|xls)$", "");
            DataFormatter dataFormatter = new DataFormatter();

            for (int i = 0; i < workbook.getNumberOfSheets(); i++) {
                Sheet sheet = workbook.getSheetAt(i);
                String sheetName = sanitizeFilename(sheet.getSheetName());
                Path outputPath = outputDir.resolve(baseFilename + "_" + sheetName + ".csv");

                try (FileWriter fileWriter = new FileWriter(outputPath.toFile());
                     CSVWriter csvWriter = new CSVWriter(fileWriter)) {

                    for (Row row : sheet) {
                        List<String> rowData = new ArrayList<>();
                        int lastCell = row.getLastCellNum();
                        
                        for (int j = 0; j < lastCell; j++) {
                            Cell cell = row.getCell(j);
                            String cellValue = cell != null ? dataFormatter.formatCellValue(cell) : "";
                            rowData.add(cellValue);
                        }
                        csvWriter.writeNext(rowData.toArray(new String[0]));
                    }
                }
            }
        }
    }

    // SAX-based streaming parser for large files
    private void convertSingleSheetSAX(Path inputPath, Path outputPath, int sheetIndex) throws IOException {
        try (FileWriter fileWriter = new FileWriter(outputPath.toFile());
             CSVWriter csvWriter = new CSVWriter(fileWriter);
             OPCPackage pkg = OPCPackage.open(inputPath.toFile())) {
            
            XSSFReader reader = new XSSFReader(pkg);
            SharedStringsTable sst = (SharedStringsTable) reader.getSharedStringsTable();
            
            SAXParserFactory saxFactory = SAXParserFactory.newInstance();
            SAXParser saxParser = saxFactory.newSAXParser();
            XMLReader xmlReader = saxParser.getXMLReader();
            
            SheetToCSVHandler handler = new SheetToCSVHandler(csvWriter);
            ContentHandler contentHandler = new XSSFSheetXMLHandler(
                reader.getStylesTable(), sst, handler, false);
            
            xmlReader.setContentHandler(contentHandler);
            
            XSSFReader.SheetIterator sheets = (XSSFReader.SheetIterator) reader.getSheetsData();
            int currentIndex = 0;
            while (sheets.hasNext()) {
                InputStream sheetStream = sheets.next();
                if (currentIndex == sheetIndex) {
                    InputSource sheetSource = new InputSource(sheetStream);
                    xmlReader.parse(sheetSource);
                    sheetStream.close();
                    break;
                }
                sheetStream.close();
                currentIndex++;
            }
        } catch (Exception e) {
            throw new IOException("Error processing large XLSX file with SAX parser", e);
        }
    }

    private void convertAllSheetsSAX(Path inputPath, Path outputDir) throws IOException {
        try (OPCPackage pkg = OPCPackage.open(inputPath.toFile())) {
            
            String baseFilename = inputPath.getFileName().toString().replaceAll("\\.(xlsx|xls)$", "");
            XSSFReader reader = new XSSFReader(pkg);
            SharedStringsTable sst = (SharedStringsTable) reader.getSharedStringsTable();
            
            XSSFReader.SheetIterator sheets = (XSSFReader.SheetIterator) reader.getSheetsData();
            
            while (sheets.hasNext()) {
                InputStream sheetStream = sheets.next();
                String sheetName = sanitizeFilename(sheets.getSheetName());
                Path outputPath = outputDir.resolve(baseFilename + "_" + sheetName + ".csv");
                
                try (FileWriter fileWriter = new FileWriter(outputPath.toFile());
                     CSVWriter csvWriter = new CSVWriter(fileWriter)) {
                    
                    SAXParserFactory saxFactory = SAXParserFactory.newInstance();
                    SAXParser saxParser = saxFactory.newSAXParser();
                    XMLReader xmlReader = saxParser.getXMLReader();
                    
                    SheetToCSVHandler handler = new SheetToCSVHandler(csvWriter);
                    ContentHandler contentHandler = new XSSFSheetXMLHandler(
                        reader.getStylesTable(), sst, handler, false);
                    
                    xmlReader.setContentHandler(contentHandler);
                    InputSource sheetSource = new InputSource(sheetStream);
                    xmlReader.parse(sheetSource);
                }
                
                sheetStream.close();
            }
        } catch (Exception e) {
            throw new IOException("Error processing large XLSX file with SAX parser", e);
        }
    }

    private String sanitizeFilename(String filename) {
        return filename.replaceAll("[^a-zA-Z0-9.-]", "_");
    }

    // Handler for SAX-based streaming parsing
    private static class SheetToCSVHandler implements SheetContentsHandler {
        private final CSVWriter csvWriter;
        private final List<String> currentRow;
        private int currentCol;

        public SheetToCSVHandler(CSVWriter csvWriter) {
            this.csvWriter = csvWriter;
            this.currentRow = new ArrayList<>();
            this.currentCol = 0;
        }

        @Override
        public void startRow(int rowNum) {
            currentRow.clear();
            currentCol = 0;
        }

        @Override
        public void endRow(int rowNum) {
            csvWriter.writeNext(currentRow.toArray(new String[0]));
        }

        @Override
        public void cell(String cellReference, String formattedValue, XSSFComment comment) {
            // Handle missing cells
            if (cellReference != null) {
                int thisCol = getColumnIndex(cellReference);
                while (currentCol < thisCol) {
                    currentRow.add("");
                    currentCol++;
                }
            }
            
            currentRow.add(formattedValue != null ? formattedValue : "");
            currentCol++;
        }

        private int getColumnIndex(String cellReference) {
            String columnPart = cellReference.replaceAll("[0-9]", "");
            int column = 0;
            for (int i = 0; i < columnPart.length(); i++) {
                column = column * 26 + (columnPart.charAt(i) - 'A' + 1);
            }
            return column - 1;
        }
    }
}
