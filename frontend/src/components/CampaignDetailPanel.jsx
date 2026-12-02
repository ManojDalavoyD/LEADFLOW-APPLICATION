import { useCallback, useEffect, useState } from 'react';
import { fetchCampaignEmailStatsApi } from '../api/campaignsApi';
import AlertBanner from './AlertBanner';
import CampaignImportPanel from './CampaignImportPanel';
import CampaignRelationshipsPanel from './CampaignRelationshipsPanel';
import StatusBadge from './StatusBadge';
import { CAMPAIGN_STATUS_VARIANTS, EDITABLE_CAMPAIGN_STATUSES, ROLES } from '../types/constants';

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

export default function CampaignDetailPanel({
  campaign,
  currentUser,
  canEdit,
  onEdit,
  onClose,
  onWorkflowAction,
}) {
  const [decisionMode, setDecisionMode] = useState(null); // 'reject' | 'request-changes'
  const [reason, setReason] = useState('');
  const [reasonError, setReasonError] = useState('');
  const [actionBusy, setActionBusy] = useState(false);
  const [confirmSend, setConfirmSend] = useState(false);
  const [emailStats, setEmailStats] = useState(null);

  const campaignId = campaign?.id;
  const loadEmailStats = useCallback(async () => {
    if (!campaignId) {
      return;
    }
    try {
      const stats = await fetchCampaignEmailStatsApi(campaignId);
      setEmailStats(stats);
    } catch {
      setEmailStats(null);
    }
  }, [campaignId]);

  useEffect(() => {
    loadEmailStats();
  }, [loadEmailStats]);

  if (!campaign) {
    return null;
  }

  const isEditable = EDITABLE_CAMPAIGN_STATUSES.includes(campaign.status);
  const isOwner = currentUser?.id === campaign.createdById;
  const isMarketingManager = currentUser?.role === ROLES.MARKETING_MANAGER;
  const canReview = isMarketingManager && !isOwner && campaign.status === 'PENDING_APPROVAL';
  const canSubmit = canEdit && isEditable;
  const canActivate = (canEdit || isMarketingManager) && campaign.status === 'APPROVED';
  const canSendEmails =
    canEdit && (campaign.status === 'APPROVED' || campaign.status === 'ACTIVE');
  const canCancel =
    (canEdit || isMarketingManager) &&
    (campaign.status === 'APPROVED' || campaign.status === 'ACTIVE');
  const statusHistory = buildStatusHistory(campaign);

  const runAction = async (action, payload) => {
    if (!onWorkflowAction) {
      return;
    }
    setActionBusy(true);
    try {
      await onWorkflowAction(action, campaign.id, payload);
      setDecisionMode(null);
      setConfirmSend(false);
      setReason('');
      setReasonError('');
      await loadEmailStats();
    } finally {
      setActionBusy(false);
    }
  };

  const handleDecisionSubmit = async (event) => {
    event.preventDefault();
    if (!reason.trim()) {
      setReasonError('Reason is required.');
      return;
    }
    await runAction(decisionMode, reason.trim());
  };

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

        <div style={{ display: 'flex', gap: '0.5rem', flexWrap: 'wrap' }}>
          {canEdit && isEditable && (
            <button type="button" className="lf-btn lf-btn-primary" onClick={() => onEdit(campaign)}>
              Edit Campaign
            </button>
          )}
          {canSubmit && onWorkflowAction && (
            <button
              type="button"
              className="lf-btn lf-btn-primary"
              disabled={actionBusy}
              onClick={() => runAction('submit')}
            >
              Submit for Approval
            </button>
          )}
          {canReview && onWorkflowAction && (
            <>
              <button
                type="button"
                className="lf-btn lf-btn-primary"
                disabled={actionBusy}
                onClick={() => runAction('approve')}
              >
                Approve
              </button>
              <button
                type="button"
                className="lf-btn lf-btn-secondary"
                disabled={actionBusy}
                onClick={() => {
                  setDecisionMode('request-changes');
                  setReasonError('');
                }}
              >
                Request Changes
              </button>
              <button
                type="button"
                className="lf-btn lf-btn-danger"
                disabled={actionBusy}
                onClick={() => {
                  setDecisionMode('reject');
                  setReasonError('');
                }}
              >
                Reject
              </button>
            </>
          )}
          {canActivate && onWorkflowAction && (
            <button
              type="button"
              className="lf-btn lf-btn-primary"
              disabled={actionBusy}
              onClick={() => runAction('activate')}
            >
              Activate
            </button>
          )}
          {canSendEmails && onWorkflowAction && (
            <button
              type="button"
              className="lf-btn lf-btn-primary"
              disabled={actionBusy}
              onClick={() => setConfirmSend(true)}
            >
              Send Campaign
            </button>
          )}
          {canCancel && onWorkflowAction && (
            <button
              type="button"
              className="lf-btn lf-btn-danger"
              disabled={actionBusy}
              onClick={() => runAction('cancel')}
            >
              Cancel Campaign
            </button>
          )}
          <button type="button" className="lf-btn lf-btn-secondary" onClick={onClose}>
            Close
          </button>
        </div>
      </div>

      {confirmSend && (
        <div
          className="lf-card"
          style={{ marginBottom: '1rem', backgroundColor: 'var(--bg-ivory)' }}
          role="dialog"
          aria-label="Confirm Campaign Email Distribution"
        >
          <p style={{ margin: '0 0 0.75rem' }}>
            Send campaign emails to all eligible non-unsubscribed recipients for{' '}
            <strong>{campaign.campaignCode}</strong>?
          </p>
          <div style={{ display: 'flex', gap: '0.5rem', justifyContent: 'flex-end' }}>
            <button
              type="button"
              className="lf-btn lf-btn-secondary"
              onClick={() => setConfirmSend(false)}
            >
              Cancel
            </button>
            <button
              type="button"
              className="lf-btn lf-btn-primary"
              disabled={actionBusy}
              onClick={() => runAction('send')}
            >
              {actionBusy ? 'Sending...' : 'Confirm Send'}
            </button>
          </div>
        </div>
      )}

      {decisionMode && (
        <form
          onSubmit={handleDecisionSubmit}
          className="lf-card"
          style={{ marginBottom: '1rem', backgroundColor: 'var(--bg-ivory)' }}
          aria-label="Approval Decision Form"
        >
          <div className="lf-field">
            <label htmlFor="decision-reason" className="lf-label">
              {decisionMode === 'reject' ? 'Rejection Reason' : 'Requested Changes'}
            </label>
            <textarea
              id="decision-reason"
              rows={2}
              className="lf-input"
              placeholder="Provide mandatory feedback for the Campaign Manager"
              value={reason}
              onChange={(e) => {
                setReason(e.target.value);
                if (reasonError) {
                  setReasonError('');
                }
              }}
            />
            {reasonError && <span className="lf-field-error">{reasonError}</span>}
          </div>
          <div style={{ display: 'flex', gap: '0.5rem', justifyContent: 'flex-end', marginTop: '0.75rem' }}>
            <button
              type="button"
              className="lf-btn lf-btn-secondary"
              onClick={() => {
                setDecisionMode(null);
                setReason('');
                setReasonError('');
              }}
            >
              Cancel
            </button>
            <button type="submit" className="lf-btn lf-btn-primary" disabled={actionBusy}>
              {decisionMode === 'reject' ? 'Confirm Reject' : 'Confirm Request Changes'}
            </button>
          </div>
        </form>
      )}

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

      {emailStats && (
        <div className="lf-grid lf-grid-3" style={{ marginBottom: '1rem' }} aria-label="Email Distribution Statistics">
          <div>
            <div className="lf-label">Total Recipients</div>
            <strong>{emailStats.totalRecipients}</strong>
          </div>
          <div>
            <div className="lf-label">Sent / Delivered</div>
            <strong>{emailStats.sentCount + emailStats.deliveredCount}</strong>
          </div>
          <div>
            <div className="lf-label">Pending / Unsubscribed</div>
            <strong>{emailStats.pendingCount} / {emailStats.unsubscribedCount}</strong>
          </div>
        </div>
      )}

      <CampaignImportPanel campaignId={campaign.id} canUpload={canEdit} />
      <CampaignRelationshipsPanel campaignId={campaign.id} />
    </section>
  );
}
