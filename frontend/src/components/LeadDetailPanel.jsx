import { useEffect, useState } from 'react';
import { addLeadActivityApi, convertLeadApi, updateLeadStatusApi } from '../api/leadsApi';
import { createQuoteApi, fetchLeadQuotesApi } from '../api/quotesApi';
import {
  EDITABLE_LEAD_STATUSES,
  LEAD_ACTIVITY_TYPES,
  LEAD_STATUS_VARIANTS,
  PRODUCT_BADGE_VARIANTS,
} from '../types/constants';
import { getErrorMessage } from '../utils/errorFormatter';
import AlertBanner from './AlertBanner';
import StatusBadge from './StatusBadge';

export default function LeadDetailPanel({
  lead,
  canManage = false,
  onClose,
  onLeadUpdated,
}) {
  const [targetStatus, setTargetStatus] = useState(lead.status);
  const [lostReason, setLostReason] = useState(lead.lostReason || '');
  const [statusSubmitting, setStatusSubmitting] = useState(false);

  const [activityType, setActivityType] = useState('CALL');
  const [description, setDescription] = useState('');
  const [activitySubmitting, setActivitySubmitting] = useState(false);

  const [quotes, setQuotes] = useState([]);
  const [quotesLoading, setQuotesLoading] = useState(false);
  const [coverageAmount, setCoverageAmount] = useState('500000');
  const [customerAge, setCustomerAge] = useState(
    lead.contactAge != null ? String(lead.contactAge) : '',
  );
  const [quoteSubmitting, setQuoteSubmitting] = useState(false);
  const [convertingQuoteId, setConvertingQuoteId] = useState(null);

  const [feedback, setFeedback] = useState(null);

  useEffect(() => {
    setTargetStatus(lead.status);
    setLostReason(lead.lostReason || '');
    setCustomerAge(lead.contactAge != null ? String(lead.contactAge) : '');
    setFeedback(null);

    let active = true;
    setQuotesLoading(true);
    fetchLeadQuotesApi(lead.id)
      .then((data) => {
        if (active) {
          setQuotes(Array.isArray(data) ? data : []);
        }
      })
      .catch(() => {
        if (active) {
          setQuotes([]);
        }
      })
      .finally(() => {
        if (active) {
          setQuotesLoading(false);
        }
      });

    return () => {
      active = false;
    };
  }, [lead.id, lead.status, lead.lostReason, lead.contactAge]);

  const handleStatusSubmit = async (event) => {
    event.preventDefault();
    setFeedback(null);

    if (targetStatus === 'LOST' && !lostReason.trim()) {
      setFeedback({
        variant: 'danger',
        message: 'A lost reason is required when marking a lead as LOST.',
      });
      return;
    }

    setStatusSubmitting(true);
    try {
      const updated = await updateLeadStatusApi(lead.id, {
        status: targetStatus,
        lostReason: targetStatus === 'LOST' ? lostReason.trim() : null,
      });
      setFeedback({ variant: 'success', message: `Lead status updated to ${updated.status}.` });
      if (onLeadUpdated) {
        await onLeadUpdated(updated);
      }
    } catch (err) {
      setFeedback({
        variant: 'danger',
        message: getErrorMessage(err, 'Unable to update lead status.'),
      });
    } finally {
      setStatusSubmitting(false);
    }
  };

  const handleActivitySubmit = async (event) => {
    event.preventDefault();
    setFeedback(null);

    if (!description.trim()) {
      setFeedback({
        variant: 'danger',
        message: 'Please enter an activity description before logging.',
      });
      return;
    }

    setActivitySubmitting(true);
    try {
      const createdActivity = await addLeadActivityApi(lead.id, {
        activityType,
        description: description.trim(),
      });
      setDescription('');
      setFeedback({
        variant: 'success',
        message: `${createdActivity.activityType} activity recorded.`,
      });
      if (onLeadUpdated) {
        const updatedLead = {
          ...lead,
          activities: [...(lead.activities || []), createdActivity],
        };
        await onLeadUpdated(updatedLead);
      }
    } catch (err) {
      setFeedback({
        variant: 'danger',
        message: getErrorMessage(err, 'Unable to log lead activity.'),
      });
    } finally {
      setActivitySubmitting(false);
    }
  };

  const canEditStatus = canManage && lead.status !== 'CONVERTED';

  return (
    <div style={{ display: 'grid', gap: '1rem' }}>
      <div
        style={{
          display: 'flex',
          justifyContent: 'space-between',
          alignItems: 'center',
          flexWrap: 'wrap',
          gap: '0.75rem',
        }}
      >
        <div style={{ display: 'flex', alignItems: 'center', gap: '0.6rem', flexWrap: 'wrap' }}>
          <h3 style={{ margin: 0, color: 'var(--brand-navy)' }}>
            Lead #{lead.id} — {lead.contactName}
          </h3>
          <StatusBadge variant={PRODUCT_BADGE_VARIANTS[lead.productCode] || 'neutral'}>
            {lead.productCode}
          </StatusBadge>
          <StatusBadge variant={LEAD_STATUS_VARIANTS[lead.status] || 'neutral'}>
            {lead.status}
          </StatusBadge>
        </div>
        <button type="button" className="lf-btn lf-btn-secondary" onClick={onClose}>
          Close
        </button>
      </div>

      {feedback && <AlertBanner variant={feedback.variant} message={feedback.message} />}

      <div
        style={{
          display: 'grid',
          gridTemplateColumns: 'repeat(auto-fit, minmax(220px, 1fr))',
          gap: '0.75rem',
          padding: '0.85rem',
          background: 'var(--bg-ivory)',
          borderRadius: '8px',
        }}
      >
        <div>
          <div style={{ fontSize: '0.8rem', color: 'var(--text-muted)' }}>Customer Contact</div>
          <div style={{ fontWeight: 600 }}>{lead.contactName}</div>
          <div style={{ fontSize: '0.88rem' }}>{lead.contactEmail}</div>
          <div style={{ fontSize: '0.88rem' }}>{lead.contactPhone}</div>
          <div style={{ fontSize: '0.85rem', color: 'var(--text-muted)' }}>
            Age {lead.contactAge} • {lead.contactStateCode} {lead.contactPostalCode}
          </div>
        </div>
        <div>
          <div style={{ fontSize: '0.8rem', color: 'var(--text-muted)' }}>Campaign & Assignment</div>
          <div style={{ fontWeight: 600 }}>
            {lead.campaignCode ? `${lead.campaignCode} — ${lead.campaignName}` : 'Direct Lead'}
          </div>
          <div style={{ fontSize: '0.88rem' }}>Product: {lead.productName}</div>
          {lead.campaignManagerName && (
            <div style={{ fontSize: '0.88rem' }}>
              Campaign Manager: {lead.campaignManagerName} ({lead.campaignManagerEmail})
            </div>
          )}
          <div style={{ fontSize: '0.88rem' }}>
            Assigned Agent: {lead.assignedAgentName || 'Unassigned'}
          </div>
          {lead.lostReason && (
            <div style={{ fontSize: '0.88rem', color: 'var(--danger-text, #9b1c1c)' }}>
              Lost Reason: {lead.lostReason}
            </div>
          )}
        </div>
      </div>

      {canEditStatus && (
        <form
          onSubmit={handleStatusSubmit}
          style={{
            display: 'grid',
            gap: '0.75rem',
            padding: '0.85rem',
            border: '1px solid var(--border-subtle, #dce5f0)',
            borderRadius: '8px',
          }}
        >
          <div style={{ fontWeight: 600, color: 'var(--brand-navy)' }}>Update Lead Status</div>
          <div style={{ display: 'flex', flexWrap: 'wrap', gap: '0.75rem', alignItems: 'flex-end' }}>
            <div className="lf-field" style={{ minWidth: '180px', marginBottom: 0 }}>
              <label className="lf-label" htmlFor="lead-detail-status">
                New Status
              </label>
              <select
                id="lead-detail-status"
                className="lf-input"
                value={targetStatus}
                onChange={(e) => setTargetStatus(e.target.value)}
              >
                {EDITABLE_LEAD_STATUSES.map((status) => (
                  <option key={status} value={status}>
                    {status}
                  </option>
                ))}
              </select>
            </div>

            {targetStatus === 'LOST' && (
              <div className="lf-field" style={{ flex: '1 1 260px', marginBottom: 0 }}>
                <label className="lf-label" htmlFor="lead-lost-reason">
                  Lost Reason (Required)
                </label>
                <input
                  id="lead-lost-reason"
                  className="lf-input"
                  type="text"
                  value={lostReason}
                  onChange={(e) => setLostReason(e.target.value)}
                  placeholder="Enter reason customer declined or deferred"
                />
              </div>
            )}

            <button
              type="submit"
              className="lf-btn lf-btn-primary"
              disabled={statusSubmitting}
            >
              {statusSubmitting ? 'Updating...' : 'Update Status'}
            </button>
          </div>
        </form>
      )}

      <div style={{ display: 'grid', gap: '0.75rem' }}>
        <div style={{ fontWeight: 600, color: 'var(--brand-navy)' }}>Activity Timeline</div>
        {lead.activities?.length ? (
          <ul style={{ margin: 0, paddingLeft: '1.25rem', display: 'grid', gap: '0.35rem' }}>
            {lead.activities.map((act) => (
              <li key={act.id}>
                <strong>{act.activityType}</strong>: {act.description}
                {act.createdByName ? ` (${act.createdByName})` : ''}
              </li>
            ))}
          </ul>
        ) : (
          <div style={{ fontSize: '0.9rem', color: 'var(--text-muted)' }}>
            No activities recorded yet.
          </div>
        )}

        {canManage && (
          <form
            onSubmit={handleActivitySubmit}
            style={{
              display: 'grid',
              gap: '0.75rem',
              padding: '0.85rem',
              border: '1px solid var(--border-subtle, #dce5f0)',
              borderRadius: '8px',
            }}
          >
            <div style={{ fontWeight: 600, color: 'var(--brand-navy)' }}>
              Add Follow-Up / Call / Note
            </div>
            <div style={{ display: 'flex', flexWrap: 'wrap', gap: '0.75rem', alignItems: 'flex-end' }}>
              <div className="lf-field" style={{ minWidth: '160px', marginBottom: 0 }}>
                <label className="lf-label" htmlFor="lead-activity-type">
                  Activity Type
                </label>
                <select
                  id="lead-activity-type"
                  className="lf-input"
                  value={activityType}
                  onChange={(e) => setActivityType(e.target.value)}
                >
                  {LEAD_ACTIVITY_TYPES.map((type) => (
                    <option key={type} value={type}>
                      {type}
                    </option>
                  ))}
                </select>
              </div>
              <div className="lf-field" style={{ flex: '1 1 260px', marginBottom: 0 }}>
                <label className="lf-label" htmlFor="lead-activity-description">
                  Notes / Outcome
                </label>
                <input
                  id="lead-activity-description"
                  className="lf-input"
                  type="text"
                  value={description}
                  onChange={(e) => setDescription(e.target.value)}
                  placeholder="Summary of call, follow-up, or customer note"
                />
              </div>
              <button
                type="submit"
                className="lf-btn lf-btn-primary"
                disabled={activitySubmitting}
              >
                {activitySubmitting ? 'Saving...' : 'Log Activity'}
              </button>
            </div>
          </form>
        )}
      </div>

      <div style={{ display: 'grid', gap: '0.75rem' }}>
        <div style={{ fontWeight: 600, color: 'var(--brand-navy)' }}>
          Quotes &amp; Pricing Snapshots
        </div>
        {quotesLoading ? (
          <div style={{ fontSize: '0.9rem', color: 'var(--text-muted)' }}>Loading quotes...</div>
        ) : quotes.length ? (
          <div className="lf-table-wrap">
            <table className="lf-table">
              <thead>
                <tr>
                  <th>Quote #</th>
                  <th>Coverage</th>
                  <th>Premium</th>
                  <th>Threshold</th>
                  <th>Rule</th>
                  <th>Status</th>
                  <th>Expires</th>
                  {canManage && lead.status !== 'CONVERTED' && lead.status !== 'LOST' && (
                    <th>Action</th>
                  )}
                </tr>
              </thead>
              <tbody>
                {quotes.map((q) => (
                  <tr key={q.id}>
                    <td>{q.quoteNumber}</td>
                    <td>{q.coverageAmount}</td>
                    <td>{q.calculatedPremium}</td>
                    <td>{q.thresholdSnapshot}</td>
                    <td>v{q.pricingRuleVersion}</td>
                    <td>
                      <StatusBadge
                        variant={
                          q.status === 'APPROVED' || q.status === 'ACCEPTED'
                            ? 'success'
                            : q.status === 'REJECTED' || q.status === 'EXPIRED'
                              ? 'danger'
                              : 'warning'
                        }
                      >
                        {q.status}
                      </StatusBadge>
                    </td>
                    <td>{q.expiresAt ? new Date(q.expiresAt).toLocaleDateString() : '—'}</td>
                    {canManage && lead.status !== 'CONVERTED' && lead.status !== 'LOST' && (
                      <td>
                        {q.status === 'APPROVED' && !q.expired ? (
                          <button
                            type="button"
                            className="lf-btn lf-btn-primary"
                            disabled={convertingQuoteId === q.id}
                            onClick={async () => {
                              setFeedback(null);
                              setConvertingQuoteId(q.id);
                              try {
                                const result = await convertLeadApi(lead.id, q.id);
                                setQuotes((prev) =>
                                  prev.map((item) =>
                                    item.id === q.id ? { ...item, status: 'ACCEPTED' } : item,
                                  ),
                                );
                                setFeedback({
                                  variant: 'success',
                                  message: `Lead converted! Customer ${result.customerNumber} created.`,
                                });
                                if (onLeadUpdated) {
                                  await onLeadUpdated({ ...lead, status: 'CONVERTED' });
                                }
                              } catch (err) {
                                setFeedback({
                                  variant: 'danger',
                                  message: getErrorMessage(err, 'Unable to convert lead.'),
                                });
                              } finally {
                                setConvertingQuoteId(null);
                              }
                            }}
                          >
                            {convertingQuoteId === q.id ? 'Converting...' : 'Convert Lead'}
                          </button>
                        ) : (
                          '—'
                        )}
                      </td>
                    )}
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        ) : (
          <div style={{ fontSize: '0.9rem', color: 'var(--text-muted)' }}>
            No quotes generated yet.
          </div>
        )}

        {canManage && lead.status !== 'CONVERTED' && lead.status !== 'LOST' && (
          <form
            onSubmit={async (event) => {
              event.preventDefault();
              setFeedback(null);
              const parsedCoverage = Number(coverageAmount);
              if (!Number.isFinite(parsedCoverage) || parsedCoverage <= 0) {
                setFeedback({
                  variant: 'danger',
                  message: 'Coverage amount must be greater than zero.',
                });
                return;
              }
              setQuoteSubmitting(true);
              try {
                const payload = {
                  coverageAmount: parsedCoverage,
                  ...(customerAge.trim() ? { customerAge: Number(customerAge) } : {}),
                };
                const created = await createQuoteApi(lead.id, payload);
                setQuotes((prev) => [created, ...prev]);
                setFeedback({
                  variant: 'success',
                  message: `Quote ${created.quoteNumber} generated (${created.status}).`,
                });
                if (onLeadUpdated) {
                  await onLeadUpdated({ ...lead, status: 'QUOTED' });
                }
              } catch (err) {
                setFeedback({
                  variant: 'danger',
                  message: getErrorMessage(err, 'Unable to generate quote.'),
                });
              } finally {
                setQuoteSubmitting(false);
              }
            }}
            style={{
              display: 'grid',
              gap: '0.75rem',
              padding: '0.85rem',
              border: '1px solid var(--border-subtle, #dce5f0)',
              borderRadius: '8px',
            }}
          >
            <div style={{ fontWeight: 600, color: 'var(--brand-navy)' }}>Generate Quote</div>
            <div style={{ display: 'flex', flexWrap: 'wrap', gap: '0.75rem', alignItems: 'flex-end' }}>
              <div className="lf-field" style={{ minWidth: '140px', marginBottom: 0 }}>
                <label className="lf-label" htmlFor="quote-customer-age">
                  Customer Age
                </label>
                <input
                  id="quote-customer-age"
                  className="lf-input"
                  type="number"
                  min="0"
                  max="120"
                  value={customerAge}
                  onChange={(e) => setCustomerAge(e.target.value)}
                />
              </div>
              <div className="lf-field" style={{ minWidth: '180px', marginBottom: 0 }}>
                <label className="lf-label" htmlFor="quote-coverage-amount">
                  Coverage Amount
                </label>
                <input
                  id="quote-coverage-amount"
                  className="lf-input"
                  type="number"
                  min="1"
                  step="0.01"
                  value={coverageAmount}
                  onChange={(e) => setCoverageAmount(e.target.value)}
                />
              </div>
              <button
                type="submit"
                className="lf-btn lf-btn-primary"
                disabled={quoteSubmitting}
              >
                {quoteSubmitting ? 'Generating...' : 'Generate Quote'}
              </button>
            </div>
          </form>
        )}
      </div>
    </div>
  );
}
