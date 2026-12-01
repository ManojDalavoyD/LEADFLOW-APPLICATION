import { useCallback, useEffect, useState } from 'react';
import {
  downloadImportReportCsvApi,
  fetchCampaignImportsApi,
  uploadCampaignCsvApi,
} from '../api/campaignsApi';
import { getErrorMessage } from '../utils/errorFormatter';
import { downloadSampleContactsCsv, triggerBlobDownload } from '../utils/sampleCsv';
import AlertBanner from './AlertBanner';
import DataTable from './DataTable';
import LoadingSpinner from './LoadingSpinner';
import StatusBadge from './StatusBadge';

const ROW_RESULT_VARIANTS = {
  ACCEPTED: 'success',
  REJECTED: 'danger',
  DUPLICATE: 'warning',
};

const IMPORT_STATUS_VARIANTS = {
  COMPLETED: 'success',
  UPLOADED: 'info',
  PROCESSING: 'warning',
  FAILED: 'danger',
};

function formatDateTime(value) {
  if (!value) {
    return '—';
  }
  const parsed = new Date(value);
  return Number.isNaN(parsed.getTime()) ? value : parsed.toLocaleString();
}

export default function CampaignImportPanel({ campaignId, canUpload }) {
  const [imports, setImports] = useState([]);
  const [selectedImportId, setSelectedImportId] = useState(null);
  const [selectedFile, setSelectedFile] = useState(null);
  const [loading, setLoading] = useState(true);
  const [uploading, setUploading] = useState(false);
  const [downloading, setDownloading] = useState(false);
  const [feedback, setFeedback] = useState(null);

  const loadImports = useCallback(async () => {
    setLoading(true);
    try {
      const list = await fetchCampaignImportsApi(campaignId);
      const items = Array.isArray(list) ? list : [];
      setImports(items);
      if (items.length > 0) {
        setSelectedImportId((prev) =>
          prev && items.some((item) => item.id === prev) ? prev : items[0].id
        );
      } else {
        setSelectedImportId(null);
      }
    } catch (err) {
      setFeedback({ variant: 'error', text: getErrorMessage(err, 'Unable to load import history.') });
    } finally {
      setLoading(false);
    }
  }, [campaignId]);

  useEffect(() => {
    loadImports();
  }, [loadImports]);

  const selectedImport = imports.find((item) => item.id === selectedImportId) || null;
  const reportRows = Array.isArray(selectedImport?.validationReport?.rows)
    ? selectedImport.validationReport.rows
    : [];

  const handleUpload = async (event) => {
    event.preventDefault();
    if (!selectedFile) {
      setFeedback({ variant: 'error', text: 'Please select a .csv file to upload.' });
      return;
    }
    setUploading(true);
    setFeedback(null);
    try {
      const created = await uploadCampaignCsvApi(campaignId, selectedFile);
      setSelectedFile(null);
      setSelectedImportId(created.id);
      setFeedback({
        variant: 'success',
        text: `Imported ${created.originalFileName}: ${created.acceptedCount} accepted, ${created.rejectedCount} rejected, ${created.duplicateCount} duplicate.`,
      });
      await loadImports();
    } catch (err) {
      setFeedback({ variant: 'error', text: getErrorMessage(err, 'Failed to upload CSV file.') });
    } finally {
      setUploading(false);
    }
  };

  const handleDownloadReport = async (rejectedOnly) => {
    if (!selectedImport) {
      return;
    }
    setDownloading(true);
    setFeedback(null);
    try {
      const blob = await downloadImportReportCsvApi(selectedImport.id, rejectedOnly);
      const filename = rejectedOnly
        ? `import-${selectedImport.id}-rejected-report.csv`
        : `import-${selectedImport.id}-report.csv`;
      triggerBlobDownload(blob, filename);
    } catch (err) {
      setFeedback({ variant: 'error', text: getErrorMessage(err, 'Unable to download CSV report.') });
    } finally {
      setDownloading(false);
    }
  };

  const rowColumns = [
    { key: 'rowNumber', header: 'CSV Row' },
    { key: 'fullName', header: 'Name' },
    { key: 'email', header: 'Email' },
    {
      key: 'status',
      header: 'Result',
      render: (row) => (
        <StatusBadge variant={ROW_RESULT_VARIANTS[row.status] || 'neutral'}>
          {row.status}
        </StatusBadge>
      ),
    },
    {
      key: 'reason',
      header: 'Reason',
      render: (row) => (row.errorCode ? `${row.errorCode}: ${row.reason}` : row.reason || '—'),
    },
  ];

  return (
    <section
      className="lf-card"
      style={{ marginTop: '1.25rem', backgroundColor: 'var(--bg-ivory)' }}
      aria-label="Contact CSV Import & Validation Report"
    >
      <div
        style={{
          display: 'flex',
          justifyContent: 'space-between',
          alignItems: 'center',
          gap: '0.75rem',
          flexWrap: 'wrap',
          marginBottom: '1rem',
        }}
      >
        <div>
          <h4 style={{ margin: 0, color: 'var(--brand-navy)' }}>Contact CSV Import & Validation</h4>
          <p style={{ margin: '0.2rem 0 0', fontSize: '0.88rem', color: 'var(--text-muted)' }}>
            Required headers: <code>full_name,email,phone,age,state,postal_code</code>
          </p>
        </div>

        <button
          type="button"
          className="lf-btn lf-btn-secondary"
          onClick={downloadSampleContactsCsv}
        >
          Download Sample CSV
        </button>
      </div>

      {feedback && (
        <div style={{ marginBottom: '1rem' }}>
          <AlertBanner variant={feedback.variant} message={feedback.text} />
        </div>
      )}

      {canUpload && (
        <form
          onSubmit={handleUpload}
          style={{
            display: 'flex',
            gap: '0.75rem',
            alignItems: 'flex-end',
            flexWrap: 'wrap',
            marginBottom: '1.25rem',
          }}
        >
          <div className="lf-field" style={{ flex: '1 1 260px' }}>
            <label htmlFor="csv-upload-input" className="lf-label">Upload Contact CSV</label>
            <input
              id="csv-upload-input"
              type="file"
              accept=".csv,text/csv"
              className="lf-input"
              onChange={(e) => setSelectedFile(e.target.files?.[0] || null)}
            />
          </div>
          <button type="submit" className="lf-btn lf-btn-primary" disabled={uploading}>
            {uploading ? 'Uploading...' : 'Upload & Validate CSV'}
          </button>
        </form>
      )}

      {loading ? (
        <LoadingSpinner label="Loading import reports..." />
      ) : !selectedImport ? (
        <div className="lf-alert lf-alert-info" role="status">
          No CSV imports have been uploaded for this campaign yet.
        </div>
      ) : (
        <div className="lf-grid" style={{ gap: '1rem' }}>
          {imports.length > 1 && (
            <div className="lf-field" style={{ maxWidth: '360px' }}>
              <label htmlFor="import-batch-select" className="lf-label">Import Batch</label>
              <select
                id="import-batch-select"
                className="lf-select"
                value={selectedImport.id}
                onChange={(e) => setSelectedImportId(Number(e.target.value))}
              >
                {imports.map((imp) => (
                  <option key={imp.id} value={imp.id}>
                    #{imp.id} — {imp.originalFileName} ({formatDateTime(imp.createdAt)})
                  </option>
                ))}
              </select>
            </div>
          )}

          <div className="lf-grid lf-grid-3">
            <div className="lf-card">
              <div className="lf-label">Total Rows</div>
              <strong>{selectedImport.totalRows}</strong>
            </div>
            <div className="lf-card">
              <div className="lf-label">Accepted</div>
              <strong>{selectedImport.acceptedCount}</strong>
            </div>
            <div className="lf-card">
              <div className="lf-label">Rejected</div>
              <strong>{selectedImport.rejectedCount}</strong>
            </div>
            <div className="lf-card">
              <div className="lf-label">Duplicate</div>
              <strong>{selectedImport.duplicateCount}</strong>
            </div>
            <div className="lf-card">
              <div className="lf-label">Status</div>
              <StatusBadge variant={IMPORT_STATUS_VARIANTS[selectedImport.importStatus] || 'neutral'}>
                {selectedImport.importStatus}
              </StatusBadge>
            </div>
            <div className="lf-card">
              <div className="lf-label">Imported Date</div>
              <div>{formatDateTime(selectedImport.createdAt)}</div>
            </div>
          </div>

          <div style={{ display: 'flex', gap: '0.75rem', flexWrap: 'wrap' }}>
            <button
              type="button"
              className="lf-btn lf-btn-secondary"
              disabled={downloading}
              onClick={() => handleDownloadReport(false)}
            >
              Download Complete Report
            </button>
            <button
              type="button"
              className="lf-btn lf-btn-secondary"
              disabled={downloading}
              onClick={() => handleDownloadReport(true)}
            >
              Download Rejected / Duplicate Report
            </button>
          </div>

          <DataTable
            columns={rowColumns}
            rows={reportRows.map((row) => ({ ...row, id: row.rowNumber }))}
            emptyMessage="No row-level validation entries recorded."
          />
        </div>
      )}
    </section>
  );
}
