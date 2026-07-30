let allEntries = [];
let analysisEntries = [];
let sortDirection = 1;

async function selectFolder() {
  try {
    const input = document.getElementById('folderInput');
    const folder = await window.showDirectoryPicker();
    input.value = folder.name;
    const entries = [];

    for await (const entry of folder.values()) {
      if (entry.kind === 'file') {
        const file = await entry.getFile();
        entries.push({
          fileName: file.name,
          fileSize: file.size,
          extension: getExtension(file.name),
          creationDate: file.lastModified ? new Date(file.lastModified).toLocaleString() : 'N/A',
          lastModifiedDate: file.lastModified ? new Date(file.lastModified).toLocaleString() : 'N/A',
          filePath: file.name
        });
      }
    }

    allEntries = entries;
    updateStatus('Scan complete. Showing file metadata.');
    renderTable();
    updateSummary();
  } catch (error) {
    updateStatus('Folder access is not available in this browser. Use file analysis instead.');
  }
}

function renderTable() {
  const filter = document.getElementById('filterInput').value.trim().toLowerCase();
  const tbody = document.getElementById('fileTableBody');
  tbody.innerHTML = '';

  const filtered = allEntries.filter(entry => {
    if (!filter) return true;
    return entry.extension.toLowerCase() === filter || entry.fileName.toLowerCase().includes(filter);
  });

  if (!filtered.length) {
    tbody.innerHTML = '<tr><td class="empty" colspan="6">No matching files found.</td></tr>';
    return;
  }

  filtered.sort((a, b) => a.fileName.localeCompare(b.fileName) * sortDirection).forEach(entry => {
    const row = document.createElement('tr');
    row.innerHTML = `
      <td>${entry.fileName}</td>
      <td>${formatSize(entry.fileSize)}</td>
      <td>${entry.extension}</td>
      <td>${entry.creationDate}</td>
      <td>${entry.lastModifiedDate}</td>
      <td>${entry.filePath}</td>`;
    tbody.appendChild(row);
  });
}

function updateStatus(message) {
  document.getElementById('statusMessage').textContent = message;
}

function updateSummary() {
  const summary = document.getElementById('summary');
  const totalSize = allEntries.reduce((sum, entry) => sum + entry.fileSize, 0);
  const extensionCounts = {};

  allEntries.forEach(entry => {
    const ext = entry.extension;
    extensionCounts[ext] = (extensionCounts[ext] || 0) + 1;
  });

  const topExtensions = Object.entries(extensionCounts)
    .sort((a, b) => b[1] - a[1])
    .slice(0, 3)
    .map(([ext, count]) => `${ext} (${count})`)
    .join(', ') || 'None';

  summary.innerHTML = `
    <div class="summary-card">Files <strong>${allEntries.length}</strong></div>
    <div class="summary-card">Total Size <strong>${formatSize(totalSize)}</strong></div>
    <div class="summary-card">Extensions <strong>${topExtensions}</strong></div>
  `;
}

function resetResults() {
  allEntries = [];
  document.getElementById('folderInput').value = '';
  document.getElementById('filterInput').value = '';
  document.getElementById('fileTableBody').innerHTML = '<tr><td class="empty" colspan="6">No data yet. Choose a folder to begin.</td></tr>';
  document.getElementById('analysisTableBody').innerHTML = '<tr><td class="empty" colspan="7">Analyze text files to see line content, blank status, word counts, and character counts.</td></tr>';
  document.getElementById('summary').innerHTML = '<div class="summary-card">Files <strong>0</strong></div><div class="summary-card">Total Size <strong>0 B</strong></div><div class="summary-card">Extensions <strong>None</strong></div>';
  document.getElementById('analysisSummary').textContent = 'No files analyzed yet.';
  updateStatus('Choose a folder to begin scanning.');
}

function exportMetadataCSV() {
  if (!allEntries.length) {
    updateStatus('No file metadata available to export.');
    return;
  }
  const rows = [['File Name', 'Size', 'Extension', 'Created', 'Modified', 'Path']];
  allEntries.forEach(entry => rows.push([entry.fileName, entry.fileSize, entry.extension, entry.creationDate, entry.lastModifiedDate, entry.filePath]));
  const csv = rows.map(r => r.map(escapeCsv).join(',')).join('\n');
  const blob = new Blob([csv], { type: 'text/csv' });
  const link = document.createElement('a');
  link.href = URL.createObjectURL(blob);
  link.download = 'file_metadata_report.csv';
  link.click();
  updateStatus('Exported file metadata successfully.');
}

function exportAnalysisCSV() {
  if (!analysisEntries.length) {
    updateStatus('No analysis data available to export.');
    return;
  }
  const rows = [['File', 'Type', 'Line', 'Content', 'Blank?', 'Words', 'Characters']];
  analysisEntries.forEach(entry => rows.push([entry.fileName, entry.type, entry.lineNumber, entry.content, entry.blankStatus, entry.words, entry.characters]));
  const csv = rows.map(r => r.map(escapeCsv).join(',')).join('\n');
  const blob = new Blob([csv], { type: 'text/csv' });
  const link = document.createElement('a');
  link.href = URL.createObjectURL(blob);
  link.download = 'file_analysis_report.csv';
  link.click();
  updateStatus('Exported analysis data successfully.');
}

function selectFiles() {
  document.getElementById('fileInput').click();
}

document.getElementById('fileInput').addEventListener('change', async event => {
  const files = Array.from(event.target.files || []);
  if (!files.length) return;
  await processSelectedFiles(files);
  event.target.value = '';
});

async function processSelectedFiles(files) {
  analysisEntries = [];
  const metadata = files.map(file => ({
    fileName: file.name,
    fileSize: file.size,
    extension: getExtension(file.name),
    creationDate: 'N/A',
    lastModifiedDate: file.lastModified ? new Date(file.lastModified).toLocaleString() : 'N/A',
    filePath: file.name
  }));

  allEntries = metadata;
  renderTable();
  updateSummary();
  updateStatus('Loaded file metadata from selected files.');
  await analyzeFiles(files);
}

async function analyzeFiles(files) {
  const body = document.getElementById('analysisTableBody');
  body.innerHTML = '';
  analysisEntries = [];
  let processedFiles = 0;
  let processedLines = 0;

  for (const file of files) {
    const extension = getExtension(file.name).toLowerCase();
    const fileType = classifyFileType(extension);
    processedFiles++;

    if (fileType === 'text') {
      const content = await file.text();
      const lines = content.split(/\r\n|\r|\n/);
      if (lines.length === 0) {
        addAnalysisEntry(file.name, 'text', 1, '', 'Yes', 0, 0);
        processedLines++;
      } else {
        lines.forEach((line, index) => {
          const blank = line.trim().length === 0;
          const words = countWords(line);
          addAnalysisEntry(file.name, 'text', index + 1, line, blank ? 'Yes' : 'No', words, line.length);
          processedLines++;
        });
      }
    } else if (fileType === 'pdf') {
      addAnalysisEntry(file.name, 'pdf', 1, 'PDF file selected. Text extraction is not available in this lightweight build.', 'No', 0, 0);
    } else {
      addAnalysisEntry(file.name, 'other', 1, 'Unsupported file type for line analysis.', 'No', 0, 0);
    }
  }

  document.getElementById('analysisSummary').textContent = `${processedFiles} file(s), ${processedLines} line(s) analyzed.`;
  updateStatus(`Analyzed ${processedFiles} file(s).`);
}

function addAnalysisEntry(fileName, type, lineNumber, content, blankStatus, words, characters) {
  analysisEntries.push({
    fileName,
    type,
    lineNumber,
    content,
    blankStatus,
    words,
    characters
  });
  addAnalysisRow(fileName, type, lineNumber, content, blankStatus, words, characters);
}

function addAnalysisRow(fileName, type, lineNumber, content, blankStatus, words, characters) {
  const body = document.getElementById('analysisTableBody');
  const row = document.createElement('tr');
  row.innerHTML = `
    <td>${escapeHtml(fileName)}</td>
    <td>${type}</td>
    <td>${lineNumber}</td>
    <td>${escapeHtml(content)}</td>
    <td>${blankStatus}</td>
    <td>${words}</td>
    <td>${characters}</td>`;
  body.appendChild(row);
}

function classifyFileType(extension) {
  const textExtensions = ['txt', 'md', 'java', 'xml', 'json', 'html', 'css', 'js', 'ts', 'py', 'c', 'cpp', 'cs', 'log', 'csv', 'properties', 'sql', 'sh', 'bat', 'yml', 'yaml', 'rtf'];
  if (extension === 'pdf') return 'pdf';
  return textExtensions.includes(extension) ? 'text' : 'other';
}

function countWords(line) {
  const trimmed = line.trim();
  if (trimmed.length === 0) return 0;
  return trimmed.split(/\s+/).filter(Boolean).length;
}

function escapeHtml(value) {
  return value.replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;').replace(/"/g, '&quot;').replace(/'/g, '&#039;');
}

function escapeCsv(value) {
  const stringValue = String(value).replace(/"/g, '""');
  return stringValue.includes(',') || stringValue.includes('\n') ? `"${stringValue}"` : stringValue;
}

function getExtension(fileName) {
  const dot = fileName.lastIndexOf('.');
  if (dot > 0 && dot < fileName.length - 1) return fileName.substring(dot + 1).toLowerCase();
  return 'no extension';
}

function formatSize(bytes) {
  if (bytes < 1024) return bytes + ' B';
  const kb = bytes / 1024;
  if (kb < 1024) return kb.toFixed(2) + ' KB';
  const mb = kb / 1024;
  return mb.toFixed(2) + ' MB';
}

function saveData() {
  const store = {
    metadata: allEntries,
    analysis: analysisEntries
  };
  localStorage.setItem('fileAnalyzerStore', JSON.stringify(store));
  updateStatus('Saved current file data to browser storage.');
}

function loadData() {
  const raw = localStorage.getItem('fileAnalyzerStore');
  if (!raw) {
    updateStatus('No stored file data found.');
    return;
  }
  try {
    const store = JSON.parse(raw);
    allEntries = store.metadata || [];
    analysisEntries = store.analysis || [];
    renderTable();
    updateSummary();
    renderAnalysisRows();
    updateStatus('Loaded stored file data from browser storage.');
  } catch (error) {
    updateStatus('Unable to load stored file data.');
  }
}

function renderAnalysisRows() {
  const body = document.getElementById('analysisTableBody');
  body.innerHTML = '';
  if (!analysisEntries.length) {
    body.innerHTML = '<tr><td class="empty" colspan="7">No analysis data stored.</td></tr>';
    return;
  }
  analysisEntries.forEach(entry => {
    addAnalysisRow(entry.fileName, entry.type, entry.lineNumber, entry.content, entry.blankStatus, entry.words, entry.characters);
  });
}

document.getElementById('filterInput').addEventListener('input', renderTable);

const headers = document.querySelectorAll('#fileTable th');
headers[0].addEventListener('click', () => {
  sortDirection *= -1;
  renderTable();
  updateStatus(sortDirection === 1 ? 'Sorted A to Z' : 'Sorted Z to A');
});
