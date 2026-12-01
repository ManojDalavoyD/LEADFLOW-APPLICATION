import AlertBanner from './AlertBanner';
import StatusBadge from './StatusBadge';
import { CAMPAIGN_STATUS_VARIANTS, EDITABLE_CAMPAIGN_STATUSES } from '../types/constants';

function formatDateTime(value) {
  if (!value) {
    return '—';
  }
  const date = new Date(value);
  return Number.isNaN(date.getTime()) ? value : date.toLocaleString();
}

function buildStatusHistory(campaign) {
  const events = [
    {
      label: 'Created (DRAFT)',
      timestamp: campaign.createdAt,
      actor: campaign.createdByName,
    },
  ];

  if (campaign.approvedAt) {
    events.push({
      label: 'Approved',
      timestamp: campaign.approvedAt,
      actor: campaign.approvedByName || 'Marketing Manager',
    });
  }

  if (campaign.activatedAt) {
    events.push({
      label: 'Activated',
      timestamp: campaign.activatedAt,
      actor: 'System / Manager',
    });
  }

  if (campaign.completedAt) {
    events.push({
      label: 'Completed',
      timestamp: campaign.completedAt,
      actor: 'System / Manager',
    });
  }

  if (
    campaign.status !== 'DRAFT' &&
    !campaign.approvedAt &&
    !campaign.activatedAt &&
    !campaign.completedAt
  ) {
    events.push({
      label: `Current Status: ${campaign.status}`,
      timestamp: campaign.updatedAt,
      actor: campaign.approvedByName || campaign.createdByName,
    });
  }

  return events;
}

export default function CampaignDetailPanel({ campaign, canEdit, onEdit, onClose }) {
  if (!campaign) {
    return null;
  }

  const isEditable = EDITABLE_CAMPAIGN_STATUSES.includes(campaign.status);
  const statusHistory = buildStatusHistory(campaign);

  return (
    <section className="lf-card" aria-label="Campaign Details">
      <div
        style={{
          display: 'flex',
          justifyContent: 'space-between',
          alignItems: 'flex-start',
          gap: '1rem',
          flexWrap: 'wrap',
          marginBottom: '1rem',
        }}
      >
        <div>
          <div style={{ display: 'flex', alignItems: 'center', gap: '0.6rem', flexWrap: 'wrap' }}>
            <h3 style={{ margin: 0, color: 'var(--brand-navy)' }}>{campaign.name}</h3>
            <StatusBadge variant={CAMPAIGN_STATUS_VARIANTS[campaign.status] || 'neutral'}>
              {campaign.status}
            </StatusBadge>
          </div>
          <p style={{ margin: '0.25rem 0 0', color: 'var(--text-muted)', fontSize: '0.9rem' }}>
            Code: <strong>{campaign.campaignCode}</strong> &middot; Product:{' '}
            <strong>{campaign.productName}</strong> ({campaign.productCode})
          </p>
        </div>

        <div style={{ display: 'flex', gap: '0.5rem' }}>
          {canEdit && isEditable && (
            <button type="button" className="lf-btn lf-btn-primary" onClick={() => onEdit(campaign)}>
              Edit Campaign
            </button>
          )}
          <button type="button" className="lf-btn lf-btn-secondary" onClick={onClose}>
            Close
          </button>
        </div>
      </div>

      {(campaign.rejectionReason ||
        campaign.status === 'REJECTED' ||
        campaign.status === 'REQUESTED_CHANGES') && (
        <div style={{ marginBottom: '1rem' }}>
          <AlertBanner
            variant="error"
            message={
              campaign.rejectionReason
                ? `Review Feedback: ${campaign.rejectionReason}`
                : `Campaign is in ${campaign.status} status.`
            }
          />
        </div>
      )}

      {canEdit && !isEditable && (
        <div style={{ marginBottom: '1rem' }}>
          <AlertBanner
            variant="info"
            message={`Campaigns in ${campaign.status} status cannot be edited directly.`}
          />
        </div>
      )}

      <div className="lf-grid lf-grid-3" style={{ marginBottom: '1rem' }}>
        <div>
          <div className="lf-label">Budget</div>
          <div>INR {Number(campaign.budget).toLocaleString()}</div>
        </div>
        <div>
          <div className="lf-label">Schedule</div>
          <div>
            {campaign.startDate} to {campaign.endDate}
          </div>
        </div>
        <div>
          <div className="lf-label">Created By</div>
          <div>{campaign.createdByName}</div>
        </div>
      </div>

      {campaign.description && (
        <div style={{ marginBottom: '1rem' }}>
          <div className="lf-label">Description</div>
          <p style={{ margin: '0.25rem 0 0', whiteSpace: 'pre-wrap' }}>{campaign.description}</p>
        </div>
      )}

      <div>
        <h4 style={{ margin: '0 0 0.5rem', color: 'var(--brand-navy)' }}>Status History</h4>
        <ul style={{ margin: 0, paddingLeft: '1.25rem', display: 'grid', gap: '0.4rem' }}>
          {statusHistory.map((item) => (
            <li key={`${item.label}-${item.timestamp}`}>
              <strong>{item.label}</strong> — {formatDateTime(item.timestamp)}
              {item.actor ? ` (${item.actor})` : ''}
            </li>
          ))}
        </ul>
      </div>
    </section>
  );
}
