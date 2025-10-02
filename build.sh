#!/bin/bash
echo "Building XLSX to CSV Converter with Large File Support..."
mvn clean package
echo ""
echo "Build complete! Generated files:"
echo "  - target/xlsx-converter.jar"
echo "  - target/xlsx-to-csv-converter-1.0.0-dist.zip"
echo "  - target/xlsx-to-csv-converter-1.0.0-dist.tar.gz"
