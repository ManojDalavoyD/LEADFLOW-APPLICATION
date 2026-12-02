import { useEffect, useState } from 'react';
import { addLeadActivityApi, updateLeadStatusApi } from '../api/leadsApi';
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

  const [feedback, setFeedback] = useState(null);

  useEffect(() => {
    setTargetStatus(lead.status);
    setLostReason(lead.lostReason || '');
    setFeedback(null);
  }, [lead.id, lead.status, lead.lostReason]);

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
    </div>
  );
}
