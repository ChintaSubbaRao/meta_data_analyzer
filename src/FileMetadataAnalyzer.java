import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.io.BufferedWriter;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.nio.file.attribute.BasicFileAttributes;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;

public class FileMetadataAnalyzer extends JFrame {

    private final DefaultTableModel tableModel;
    private final JTable fileTable;
    private final JTextField filterField;
    private final JButton selectFolderButton;
    private final JButton exportButton;
    private final List<FileMetadataEntry> allEntries = new ArrayList<>();

    public FileMetadataAnalyzer() {
        super("File Metadata Analyzer");

        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setSize(1100, 600);
        setLocationRelativeTo(null);
        setLayout(new BorderLayout(10, 10));

        JPanel topPanel = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 10));
        selectFolderButton = new JButton("Select Folder");
        filterField = new JTextField(20);
        filterField.setToolTipText("Filter by extension, example: txt or .pdf");
        exportButton = new JButton("Export to CSV");
        exportButton.setEnabled(false);

        topPanel.add(new JLabel("Filter by extension:"));
        topPanel.add(filterField);
        topPanel.add(selectFolderButton);
        topPanel.add(exportButton);

        tableModel = new DefaultTableModel(
                new Object[]{"File Name", "File Size", "Extension", "Created", "Modified", "Path"},
                0
        );
        fileTable = new JTable(tableModel);
        fileTable.setAutoCreateRowSorter(true);

        add(topPanel, BorderLayout.NORTH);
        add(new JScrollPane(fileTable), BorderLayout.CENTER);

        selectFolderButton.addActionListener(e -> selectFolder());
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

        try (java.util.stream.Stream<Path> paths = Files.walk(folder.toPath())) {
            paths.filter(Files::isRegularFile)
                    .forEach(this::addFileMetadata);
        } catch (IOException ex) {
            showMessage("Error while scanning folder: " + ex.getMessage());
            return;
        }

        refreshTable();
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
                String filterValue = filter.startsWith(".") ? filter : "." + filter;
                if (ext.equals(filter.replace(".", "")) || ext.equals(filterValue.replace(".", "")) || entry.getFileName().toLowerCase().contains(filter)) {
                    addRow(entry);
                }
            }
        }
    }

    private void addRow(FileMetadataEntry entry) {
        tableModel.addRow(new Object[]{
                entry.getFileName(),
                entry.getFileSize(),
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

    private String formatCSV(String value) {
        if (value == null) return "";
        return value.replace(",", ";");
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
