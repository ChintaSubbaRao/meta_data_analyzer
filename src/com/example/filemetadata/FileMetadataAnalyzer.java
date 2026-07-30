package com.example.filemetadata;

import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.io.BufferedWriter;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.BasicFileAttributes;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Date;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;

public class FileMetadataAnalyzer extends JFrame {

    private final DefaultTableModel tableModel;
    private final JTable fileTable;
    private final JTextField filterField;
    private final JButton selectFolderButton;
    private final JButton exportButton;
    private final JButton clearButton;
    private final JButton analyzeFilesButton;
    private final JLabel summaryLabel;
    private final JLabel totalSizeLabel;
    private final JLabel extensionsLabel;
    private final JLabel analysisSummaryLabel;
    private final JTable analysisTable;
    private final DefaultTableModel analysisTableModel;
    private final List<FileMetadataEntry> allEntries = new ArrayList<>();
    private final Set<String> extensionSet = new LinkedHashSet<>();
    private int scannedFileCount;
    private long totalFileSize;

    public FileMetadataAnalyzer() {
        super("File Metadata Analyzer");
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setSize(1100, 600);
        setLocationRelativeTo(null);
        setLayout(new BorderLayout(10, 10));

        JPanel headerPanel = new JPanel();
        headerPanel.setLayout(new BoxLayout(headerPanel, BoxLayout.Y_AXIS));
        headerPanel.setBorder(BorderFactory.createEmptyBorder(10, 10, 5, 10));

        JLabel titleLabel = new JLabel("File Metadata Analyzer");
        titleLabel.setFont(new Font("Segoe UI", Font.BOLD, 20));
        JLabel subtitleLabel = new JLabel("Scan a folder and inspect metadata for all files.");
        subtitleLabel.setForeground(Color.GRAY.darker());
        headerPanel.add(titleLabel);
        headerPanel.add(subtitleLabel);

        JPanel topPanel = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 10));
        selectFolderButton = new JButton("Select Folder");
        filterField = new JTextField(20);
        filterField.setToolTipText("Filter by extension, example: txt or .pdf");
        exportButton = new JButton("Export to CSV");
        exportButton.setEnabled(false);
        clearButton = new JButton("Clear Results");
        analyzeFilesButton = new JButton("Analyze Files");
        summaryLabel = new JLabel("Files: 0");
        totalSizeLabel = new JLabel("Total Size: 0 B");
        extensionsLabel = new JLabel("Extensions: none");
        analysisSummaryLabel = new JLabel("Analysis: none");

        topPanel.add(new JLabel("Filter by extension:"));
        topPanel.add(filterField);
        topPanel.add(selectFolderButton);
        topPanel.add(exportButton);
        topPanel.add(clearButton);
        topPanel.add(analyzeFilesButton);

        tableModel = new DefaultTableModel(
                new Object[]{"File Name", "File Size", "Extension", "Created", "Modified", "Path"},
                0
        );
        fileTable = new JTable(tableModel);
        fileTable.setAutoCreateRowSorter(true);

        analysisTableModel = new DefaultTableModel(
                new Object[]{"File", "Type", "Line", "Content", "Blank?", "Words", "Characters"},
                0
        );
        analysisTable = new JTable(analysisTableModel);
        analysisTable.setAutoCreateRowSorter(true);

        JPanel bottomPanel = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 10));
        bottomPanel.add(summaryLabel);
        bottomPanel.add(totalSizeLabel);
        bottomPanel.add(extensionsLabel);

        JPanel headerAndControlsPanel = new JPanel(new BorderLayout(0, 6));
        headerAndControlsPanel.add(headerPanel, BorderLayout.NORTH);
        headerAndControlsPanel.add(topPanel, BorderLayout.CENTER);

        JPanel analysisPanel = new JPanel(new BorderLayout(6, 6));
        analysisPanel.setBorder(BorderFactory.createEmptyBorder(6, 10, 10, 10));
        analysisPanel.add(analysisSummaryLabel, BorderLayout.NORTH);
        analysisPanel.add(new JScrollPane(analysisTable), BorderLayout.CENTER);

        JTabbedPane tabbedPane = new JTabbedPane();
        tabbedPane.addTab("File Metadata", new JScrollPane(fileTable));
        tabbedPane.addTab("Line Analysis", analysisPanel);

        add(headerAndControlsPanel, BorderLayout.NORTH);
        add(tabbedPane, BorderLayout.CENTER);
        add(bottomPanel, BorderLayout.SOUTH);

        selectFolderButton.addActionListener(e -> selectFolder());
        clearButton.addActionListener(e -> clearResults());
        analyzeFilesButton.addActionListener(e -> analyzeSelectedFiles());
        filterField.getDocument().addDocumentListener(new javax.swing.event.DocumentListener() {
            public void insertUpdate(javax.swing.event.DocumentEvent e) { refreshTable(); }
            public void removeUpdate(javax.swing.event.DocumentEvent e) { refreshTable(); }
            public void changedUpdate(javax.swing.event.DocumentEvent e) { refreshTable(); }
        });
        exportButton.addActionListener(e -> exportToCSV());

        setVisible(true);
    }

    private void selectFolder() {
        JFileChooser chooser = new JFileChooser();
        chooser.setFileSelectionMode(JFileChooser.DIRECTORIES_ONLY);
        chooser.setDialogTitle("Select Folder");

        int result = chooser.showOpenDialog(this);
        if (result == JFileChooser.APPROVE_OPTION) {
            File selectedFolder = chooser.getSelectedFile();
            scanFolder(selectedFolder);
        }
    }

    private void scanFolder(File folder) {
        allEntries.clear();
        tableModel.setRowCount(0);
        scannedFileCount = 0;
        totalFileSize = 0;
        extensionSet.clear();

        try (Stream<Path> paths = Files.walk(folder.toPath())) {
            paths.filter(Files::isRegularFile)
                    .forEach(this::addFileMetadata);
        } catch (IOException ex) {
            showMessage("Error while scanning folder: " + ex.getMessage());
            return;
        }

        refreshTable();
        updateSummary();
        exportButton.setEnabled(!allEntries.isEmpty());
        showMessage("Scanned " + allEntries.size() + " file(s).");
    }

    private void addFileMetadata(Path path) {
        try {
            BasicFileAttributes attrs = Files.readAttributes(path, BasicFileAttributes.class);
            FileMetadataEntry entry = new FileMetadataEntry();
            entry.setFileName(path.getFileName().toString());
            entry.setFileSize(attrs.size());
            entry.setExtension(getExtension(path.getFileName().toString()));
            entry.setCreationDate(formatDate(attrs.creationTime().toMillis()));
            entry.setLastModifiedDate(formatDate(attrs.lastModifiedTime().toMillis()));
            entry.setFilePath(path.toAbsolutePath().toString());
            scannedFileCount++;
            totalFileSize += entry.getFileSize();
            extensionSet.add(entry.getExtension());
            allEntries.add(entry);
        } catch (IOException ex) {
            System.out.println("Could not read metadata for: " + path + " -> " + ex.getMessage());
        }
    }

    private void refreshTable() {
        String filter = filterField.getText().trim().toLowerCase();
        tableModel.setRowCount(0);

        for (FileMetadataEntry entry : allEntries) {
            if (filter.isEmpty()) {
                addRow(entry);
            } else {
                String ext = entry.getExtension().toLowerCase();
                String normalizedFilter = filter.startsWith(".") ? filter.substring(1) : filter;
                if (ext.equals(normalizedFilter) || entry.getFileName().toLowerCase().contains(filter)) {
                    addRow(entry);
                }
            }
        }
    }

    private void addRow(FileMetadataEntry entry) {
        tableModel.addRow(new Object[]{
                entry.getFileName(),
                formatSize(entry.getFileSize()),
                entry.getExtension(),
                entry.getCreationDate(),
                entry.getLastModifiedDate(),
                entry.getFilePath()
        });
    }

    private void exportToCSV() {
        if (allEntries.isEmpty()) {
            showMessage("No data to export.");
            return;
        }

        JFileChooser chooser = new JFileChooser();
        chooser.setDialogTitle("Save CSV Report");
        int result = chooser.showSaveDialog(this);

        if (result == JFileChooser.APPROVE_OPTION) {
            Path outputPath = chooser.getSelectedFile().toPath();
            if (!outputPath.toString().toLowerCase().endsWith(".csv")) {
                outputPath = outputPath.resolveSibling(outputPath.getFileName() + ".csv");
            }

            try (BufferedWriter writer = Files.newBufferedWriter(outputPath, StandardCharsets.UTF_8)) {
                writer.write("File Name,File Size,Extension,Created,Modified,Path\n");
                for (FileMetadataEntry entry : allEntries) {
                    writer.write(formatCSV(entry.getFileName()) + ","
                            + entry.getFileSize() + ","
                            + formatCSV(entry.getExtension()) + ","
                            + formatCSV(entry.getCreationDate()) + ","
                            + formatCSV(entry.getLastModifiedDate()) + ","
                            + formatCSV(entry.getFilePath()) + "\n");
                }
                showMessage("CSV exported successfully.");
            } catch (IOException ex) {
                showMessage("Error exporting CSV: " + ex.getMessage());
            }
        }
    }

    private void clearResults() {
        allEntries.clear();
        tableModel.setRowCount(0);
        scannedFileCount = 0;
        totalFileSize = 0;
        extensionSet.clear();
        analysisTableModel.setRowCount(0);
        analysisSummaryLabel.setText("Analysis: none");
        updateSummary();
        exportButton.setEnabled(false);
    }

    private void updateSummary() {
        summaryLabel.setText("Files: " + scannedFileCount);
        totalSizeLabel.setText("Total Size: " + formatSize(totalFileSize));
        extensionsLabel.setText("Extensions: " + (extensionSet.isEmpty() ? "none" : String.join(", ", extensionSet)));
    }

    private void analyzeSelectedFiles() {
        JFileChooser chooser = new JFileChooser();
        chooser.setMultiSelectionEnabled(true);
        chooser.setDialogTitle("Select files to analyze");

        int result = chooser.showOpenDialog(this);
        if (result != JFileChooser.APPROVE_OPTION) {
            return;
        }

        File[] selectedFiles = chooser.getSelectedFiles();
        if (selectedFiles == null || selectedFiles.length == 0) {
            return;
        }

        analysisTableModel.setRowCount(0);
        int processedFiles = 0;
        int processedLines = 0;

        for (File file : selectedFiles) {
            if (!file.exists() || !file.isFile()) {
                continue;
            }
            processedFiles++;

            String fileType = classifyFileType(file);
            if ("text".equals(fileType)) {
                try {
                    List<String> lines = Files.readAllLines(file.toPath(), StandardCharsets.UTF_8);
                    for (int i = 0; i < lines.size(); i++) {
                        String line = lines.get(i);
                        processedLines++;
                        addAnalysisRow(file.getName(), fileType, i + 1, line,
                                line.trim().isEmpty() ? "Yes" : "No",
                                countWords(line), line.length());
                    }
                } catch (IOException ex) {
                    addAnalysisRow(file.getName(), fileType, 1, "Unable to read file: " + ex.getMessage(),
                            "No", 0, 0);
                }
            } else if ("pdf".equals(fileType)) {
                addAnalysisRow(file.getName(), fileType, 1,
                        "PDF file selected. Text extraction is not available in this lightweight build.",
                        "No", 0, 0);
            } else {
                addAnalysisRow(file.getName(), fileType, 1,
                        "Unsupported file type for line analysis.",
                        "No", 0, 0);
            }
        }

        analysisSummaryLabel.setText("Analysis: " + processedFiles + " file(s), " + processedLines + " line(s)");
        if (analysisTableModel.getRowCount() == 0) {
            analysisSummaryLabel.setText("Analysis: no supported files");
        }
        showMessage("Analysis completed for " + processedFiles + " file(s).");
    }

    private void addAnalysisRow(String fileName, String fileType, int lineNumber, String content,
                                String blankStatus, int words, int characters) {
        analysisTableModel.addRow(new Object[]{fileName, fileType, lineNumber, content, blankStatus, words, characters});
    }

    private String classifyFileType(File file) {
        String fileName = file.getName().toLowerCase();
        int dot = fileName.lastIndexOf('.');
        if (dot > 0 && dot < fileName.length() - 1) {
            String extension = fileName.substring(dot + 1);
            if ("pdf".equals(extension)) {
                return "pdf";
            }
            List<String> textExtensions = Arrays.asList(
                    "txt", "md", "java", "xml", "json", "html", "css", "js", "ts", "py",
                    "c", "cpp", "cs", "log", "csv", "properties", "sql", "sh", "bat", "yml",
                    "yaml", "rtf"
            );
            return textExtensions.contains(extension) ? "text" : "other";
        }
        return "other";
    }

    private int countWords(String line) {
        if (line.trim().isEmpty()) {
            return 0;
        }
        return line.trim().split("\\s+").length;
    }

    private String formatSize(long bytes) {
        if (bytes < 1024) {
            return bytes + " B";
        }
        double kb = bytes / 1024.0;
        if (kb < 1024) {
            return String.format("%.2f KB", kb);
        }
        double mb = kb / 1024.0;
        if (mb < 1024) {
            return String.format("%.2f MB", mb);
        }
        return String.format("%.2f GB", mb / 1024.0);
    }

    private String formatCSV(String value) {
        return value == null ? "" : value.replace(",", ";");
    }

    private String getExtension(String fileName) {
        int dot = fileName.lastIndexOf('.');
        if (dot > 0 && dot < fileName.length() - 1) {
            return fileName.substring(dot + 1);
        }
        return "no extension";
    }

    private String formatDate(long millis) {
        return new SimpleDateFormat("yyyy-MM-dd HH:mm:ss").format(new Date(millis));
    }

    private void showMessage(String message) {
        JOptionPane.showMessageDialog(this, message);
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(FileMetadataAnalyzer::new);
    }
}

class FileMetadataEntry {
    private String fileName;
    private long fileSize;
    private String extension;
    private String creationDate;
    private String lastModifiedDate;
    private String filePath;

    public String getFileName() { return fileName; }
    public void setFileName(String fileName) { this.fileName = fileName; }

    public long getFileSize() { return fileSize; }
    public void setFileSize(long fileSize) { this.fileSize = fileSize; }

    public String getExtension() { return extension; }
    public void setExtension(String extension) { this.extension = extension; }

    public String getCreationDate() { return creationDate; }
    public void setCreationDate(String creationDate) { this.creationDate = creationDate; }

    public String getLastModifiedDate() { return lastModifiedDate; }
    public void setLastModifiedDate(String lastModifiedDate) { this.lastModifiedDate = lastModifiedDate; }

    public String getFilePath() { return filePath; }
    public void setFilePath(String filePath) { this.filePath = filePath; }
}
