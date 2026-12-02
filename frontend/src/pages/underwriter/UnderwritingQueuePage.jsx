import { useCallback, useEffect, useState } from 'react';
import { fetchUnderwriterDashboardApi } from '../../api/dashboardApi';
import {
  fetchUnderwritingQueueApi,
  submitUnderwritingDecisionApi,
} from '../../api/underwritingApi';
import AlertBanner from '../../components/AlertBanner';
import DashboardCard from '../../components/DashboardCard';
import DataTable from '../../components/DataTable';
import StatusBadge from '../../components/StatusBadge';
import { PRODUCT_BADGE_VARIANTS } from '../../types/constants';
import { getErrorMessage } from '../../utils/errorFormatter';

export default function UnderwritingQueuePage() {
  const [queue, setQueue] = useState([]);
  const [dashboard, setDashboard] = useState(null);
  const [loading, setLoading] = useState(true);
  const [selectedItem, setSelectedItem] = useState(null);
  const [reason, setReason] = useState('');
  const [submitting, setSubmitting] = useState(false);
  const [feedback, setFeedback] = useState(null);

  const loadQueue = useCallback(async () => {
    setLoading(true);
    try {
      const [items, dash] = await Promise.all([
        fetchUnderwritingQueueApi(),
        fetchUnderwriterDashboardApi().catch(() => null),
      ]);
      setQueue(Array.isArray(items) ? items : []);
      setDashboard(dash);
    } catch (err) {
      setFeedback({
        variant: 'danger',
        message: getErrorMessage(err, 'Unable to load underwriting queue.'),
      });
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    loadQueue();
  }, [loadQueue]);

  const handleDecision = async (decision) => {
    if (!selectedItem) return;
    setFeedback(null);

    if (decision === 'REJECTED' && !reason.trim()) {
      setFeedback({
        variant: 'danger',
        message: 'A decision reason is required when rejecting a quote.',
      });
      return;
    }

    setSubmitting(true);
    try {
      await submitUnderwritingDecisionApi(selectedItem.quote.id, {
        decision,
        reason: reason.trim() || null,
      });
      setFeedback({
        variant: 'success',
        message: `Quote ${selectedItem.quote.quoteNumber} ${decision.toLowerCase()}.`,
      });
      setSelectedItem(null);
      setReason('');
      await loadQueue();
    } catch (err) {
      setFeedback({
        variant: 'danger',
        message: getErrorMessage(err, 'Unable to submit underwriting decision.'),
      });
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <div style={{ display: 'grid', gap: '1.25rem' }}>
      {dashboard && (
        <div
          style={{
            display: 'grid',
            gridTemplateColumns: 'repeat(auto-fit, minmax(180px, 1fr))',
            gap: '1rem',
          }}
        >
          <DashboardCard title="Pending Underwriting" value={dashboard.pendingUnderwritingCount} />
          <DashboardCard title="Approved Quotes" value={dashboard.approvedQuotesCount} />
          <DashboardCard title="Rejected Quotes" value={dashboard.rejectedQuotesCount} />
        </div>
      )}

      <div className="lf-card">
        <div className="lf-card-header" style={{ display: 'flex', justifyContent: 'space-between' }}>
          <div>
            <h1 className="lf-page-title">Underwriting Queue</h1>
            <p className="lf-page-subtitle">
              Review quotes exceeding product approval thresholds and record permanent decisions.
            </p>
          </div>
          <button
            type="button"
            className="lf-btn lf-btn-secondary"
            onClick={loadQueue}
            disabled={loading}
          >
            Refresh
          </button>
        </div>

        {feedback && <AlertBanner variant={feedback.variant} message={feedback.message} />}

        {loading ? (
          <div style={{ padding: '1rem 0', color: 'var(--text-muted)' }}>
            Loading pending underwriting queue...
          </div>
        ) : queue.length === 0 ? (
          <div style={{ padding: '1rem 0', color: 'var(--text-muted)' }}>
            No quotes are currently pending underwriting review.
          </div>
        ) : (
          <div className="lf-table-wrap">
            <table className="lf-table">
              <thead>
                <tr>
                  <th>Quote #</th>
                  <th>Customer</th>
                  <th>Campaign</th>
                  <th>Campaign Manager</th>
                  <th>Product</th>
                  <th>Coverage</th>
                  <th>Premium</th>
                  <th>Threshold</th>
                  <th>Agent</th>
                  <th>Expires</th>
                  <th>Action</th>
                </tr>
              </thead>
              <tbody>
                {queue.map((item) => (
                  <tr key={item.quote.id}>
                    <td>{item.quote.quoteNumber}</td>
                    <td>{item.contactName}</td>
                    <td>
                      {item.campaignCode ? (
                        <div>
                          <div style={{ fontWeight: 600 }}>{item.campaignCode}</div>
                          <div style={{ fontSize: '0.8rem', color: 'var(--text-muted)' }}>
                            {item.campaignName}
                          </div>
                        </div>
                      ) : (
                        'Direct'
                      )}
                    </td>
                    <td>
                      {item.campaignManagerName ? (
                        <div>
                          <div>{item.campaignManagerName}</div>
                          <div style={{ fontSize: '0.8rem', color: 'var(--text-muted)' }}>
                            {item.campaignManagerEmail}
                          </div>
                        </div>
                      ) : (
                        '—'
                      )}
                    </td>
                    <td>
                      <StatusBadge
                        variant={PRODUCT_BADGE_VARIANTS[item.quote.productCode] || 'neutral'}
                      >
                        {item.quote.productCode}
                      </StatusBadge>
                    </td>
                    <td>{item.quote.coverageAmount}</td>
                    <td>
                      {item.quote.calculatedPremium}{' '}
                      {item.exceedsThreshold && (
                        <StatusBadge variant="warning">Exceeds Threshold</StatusBadge>
                      )}
                    </td>
                    <td>{item.quote.thresholdSnapshot}</td>
                    <td>{item.assignedAgentName || '—'}</td>
                    <td>
                      {item.quote.expiresAt
                        ? new Date(item.quote.expiresAt).toLocaleDateString()
                        : '—'}
                    </td>
                    <td>
                      <button
                        type="button"
                        className="lf-btn lf-btn-primary"
                        onClick={() => {
                          setSelectedItem(item);
                          setReason('');
                          setFeedback(null);
                        }}
                      >
                        Review
                      </button>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </div>

      {selectedItem && (
        <div className="lf-card" style={{ display: 'grid', gap: '1rem' }}>
          <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center' }}>
            <div>
              <h2 style={{ margin: 0, fontSize: '1.1rem', color: 'var(--brand-navy)' }}>
                Review Quote {selectedItem.quote.quoteNumber}
              </h2>
              <div style={{ fontSize: '0.9rem', color: 'var(--text-muted)' }}>
                {selectedItem.contactName} • {selectedItem.quote.productName} • Rule v
                {selectedItem.quote.pricingRuleVersion}
                {selectedItem.campaignCode ? ` • Campaign ${selectedItem.campaignCode}` : ''}
                {selectedItem.campaignManagerName
                  ? ` • Manager: ${selectedItem.campaignManagerName} (${selectedItem.campaignManagerEmail})`
                  : ''}
              </div>
            </div>
            <button
              type="button"
              className="lf-btn lf-btn-secondary"
              onClick={() => {
                setSelectedItem(null);
                setReason('');
              }}
            >
              Close
            </button>
          </div>

          <div
            style={{
              display: 'grid',
              gridTemplateColumns: 'repeat(auto-fit, minmax(160px, 1fr))',
              gap: '0.75rem',
            }}
          >
            <div>
              <div className="lf-label">Customer Age</div>
              <div>{selectedItem.quote.customerAgeSnapshot}</div>
            </div>
            <div>
              <div className="lf-label">Coverage Amount</div>
              <div>{selectedItem.quote.coverageAmount}</div>
            </div>
            <div>
              <div className="lf-label">Base Premium</div>
              <div>{selectedItem.quote.basePremium}</div>
            </div>
            <div>
              <div className="lf-label">Age / Coverage Factors</div>
              <div>
                {selectedItem.quote.ageFactor} × {selectedItem.quote.coverageFactor}
              </div>
            </div>
            <div>
              <div className="lf-label">Calculated Premium</div>
              <strong>{selectedItem.quote.calculatedPremium}</strong>
            </div>
            <div>
              <div className="lf-label">Approval Threshold</div>
              <div>{selectedItem.quote.thresholdSnapshot}</div>
            </div>
          </div>

          <div className="lf-field" style={{ marginBottom: 0 }}>
            <label className="lf-label" htmlFor="underwriting-decision-reason">
              Decision Reason (required for rejection)
            </label>
            <textarea
              id="underwriting-decision-reason"
              className="lf-input"
              rows={3}
              value={reason}
              onChange={(e) => setReason(e.target.value)}
              placeholder="Enter underwriting rationale or rejection reason"
            />
          </div>

          <div style={{ display: 'flex', gap: '0.75rem' }}>
            <button
              type="button"
              className="lf-btn lf-btn-primary"
              disabled={submitting}
              onClick={() => handleDecision('APPROVED')}
            >
              {submitting ? 'Submitting...' : 'Approve Quote'}
            </button>
            <button
              type="button"
              className="lf-btn lf-btn-danger"
              disabled={submitting}
              onClick={() => handleDecision('REJECTED')}
            >
              {submitting ? 'Submitting...' : 'Reject Quote'}
            </button>
          </div>
        </div>
      )}

      {dashboard && (
        <div className="lf-card">
          <h2 style={{ margin: '0 0 0.75rem 0', fontSize: '1.05rem', color: 'var(--brand-navy)' }}>
            Underwriting Review History
          </h2>
          <DataTable
            columns={[
              { key: 'quoteNumber', header: 'Quote #' },
              { key: 'contactName', header: 'Customer' },
              {
                key: 'productCode',
                header: 'Product',
                render: (row) => (
                  <StatusBadge variant={PRODUCT_BADGE_VARIANTS[row.productCode] || 'neutral'}>
                    {row.productCode}
                  </StatusBadge>
                ),
              },
              {
                key: 'decision',
                header: 'Decision',
                render: (row) => (
                  <StatusBadge variant={row.decision === 'APPROVED' ? 'success' : 'danger'}>
                    {row.decision}
                  </StatusBadge>
                ),
              },
              { key: 'underwriterName', header: 'Underwriter' },
              { key: 'reason', header: 'Reason' },
              {
                key: 'reviewedAt',
                header: 'Reviewed At',
                render: (row) => (row.reviewedAt ? new Date(row.reviewedAt).toLocaleString() : '—'),
              },
            ]}
            rows={dashboard.reviewHistory ?? []}
            emptyMessage="No underwriting reviews recorded yet."
          />
        </div>
      )}
    </div>
  );
}
