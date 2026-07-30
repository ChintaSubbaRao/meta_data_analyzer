@echo off
cd /d "%~dp0"
mkdir out 2>nul
javac -d out src\com\example\filemetadata\FileMetadataAnalyzer.java
java -cp out com.example.filemetadata.FileMetadataAnalyzer
