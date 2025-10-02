# XLSX to CSV Converter

A command-line tool for batch converting Excel (XLSX/XLS) files to CSV format with support for large datasets.

## Requirements

- Java 17 or higher
- Maven 3.6+ (for building from source)

## Features

- ✓ Single file conversion
- ✓ Batch directory processing
- ✓ Recursive directory scanning
- ✓ Multi-sheet support
- ✓ **Large file support** (automatic streaming for files > 10MB)
- ✓ **Memory-efficient processing** (handles files up to 500MB)
- ✓ Progress tracking
- ✓ Error handling and reporting
- ✓ Cross-platform support

## Building from Source

```bash
mvn clean package
```

This will create:
- `target/xlsx-converter.jar` - The executable JAR
- `target/xlsx-to-csv-converter-1.0.0-dist.zip` - Distribution package
- `target/xlsx-to-csv-converter-1.0.0-dist.tar.gz` - Distribution package

## Usage

### Basic Usage

Convert a single file:
```bash
java -jar xlsx-converter.jar myfile.xlsx
```

Or use the convenience script:
```bash
./run.sh myfile.xlsx        # Unix/Linux/Mac
run.bat myfile.xlsx         # Windows
```

### Command Options

- `<input>` - Input XLSX file or directory (required)
- `-o, --output <path>` - Output directory (default: same as input)
- `-a, --all-sheets` - Convert all sheets to separate CSV files
- `-r, --recursive` - Process subdirectories recursively
- `-v, --verbose` - Show detailed progress
- `-h, --help` - Display help message
- `-V, --version` - Show version information

### Examples

**Convert all XLSX files in a directory:**
```bash
java -jar xlsx-converter.jar /path/to/xlsx/files
```

**Convert with all sheets:**
```bash
java -jar xlsx-converter.jar input.xlsx -a
```

**Recursive batch processing:**
```bash
java -jar xlsx-converter.jar /data/reports -r -v
```

**Specify output directory:**
```bash
java -jar xlsx-converter.jar input.xlsx -o /output/csv
```

## Large File Support

The application automatically handles large datasets:

- **Files < 10MB**: Uses standard in-memory processing for speed
- **Files > 10MB**: Automatically switches to streaming SAX parser for memory efficiency
- **Maximum array size**: Configured to handle up to 500MB arrays
- **Memory usage**: Streaming mode processes data without loading entire file into memory

### Performance Tips for Large Files

1. **Increase JVM heap size** for very large files:
   ```bash
   java -Xmx4g -jar xlsx-converter.jar large-file.xlsx
   ```

2. **Use verbose mode** to monitor progress:
   ```bash
   java -jar xlsx-converter.jar large-file.xlsx -v
   ```

3. **Process one sheet at a time** instead of all sheets:
   ```bash
   java -jar xlsx-converter.jar large-file.xlsx
   # Instead of: java -jar xlsx-converter.jar large-file.xlsx -a
   ```

## Troubleshooting

### "Tried to allocate an array" Error

If you still encounter memory allocation errors with very large files:

1. Increase the byte array limit by setting JVM property:
   ```bash
   java -Dorg.apache.poi.util.POILogger=org.apache.poi.util.NullLogger \
        -Xmx8g -jar xlsx-converter.jar your-file.xlsx
   ```

2. Process sheets individually if the file has multiple sheets
3. Consider splitting the source file into smaller chunks

### Out of Memory Error

Increase JVM heap size:
```bash
java -Xmx8g -jar xlsx-converter.jar large-file.xlsx
```

## Exit Codes

- `0` - Success
- `1` - Error occurred

## Technical Details

- **Standard Processing**: Uses Apache POI XSSFWorkbook for files < 10MB
- **Streaming Processing**: Uses Apache POI SAX event-based parser for files > 10MB
- **Memory Management**: Configured IOUtils.setByteArrayMaxOverride(500_000_000)
- **CSV Writing**: Uses OpenCSV for reliable CSV generation

## License

This project is open source and available for use.
