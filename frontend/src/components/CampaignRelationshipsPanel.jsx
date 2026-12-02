import { useEffect, useState } from 'react';
import { fetchCampaignRelationshipsApi } from '../api/campaignsApi';
import { LEAD_STATUS_VARIANTS } from '../types/constants';
import { getErrorMessage } from '../utils/errorFormatter';
import AlertBanner from './AlertBanner';
import DataTable from './DataTable';
import LoadingSpinner from './LoadingSpinner';
import StatusBadge from './StatusBadge';

export default function CampaignRelationshipsPanel({ campaignId }) {
  const [data, setData] = useState(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  useEffect(() => {
    let active = true;
    if (!campaignId) {
      return undefined;
    }
    setLoading(true);
    setError('');
    fetchCampaignRelationshipsApi(campaignId)
      .then((res) => {
        if (active) {
          setData(res);
        }
      })
      .catch((err) => {
        if (active) {
          setError(getErrorMessage(err, 'Unable to load campaign relationships.'));
        }
      })
      .finally(() => {
        if (active) {
          setLoading(false);
        }
      });

    return () => {
      active = false;
    };
  }, [campaignId]);

  const agentColumns = [
    { key: 'fullName', header: 'Sales Agent' },
    { key: 'email', header: 'Email' },
    { key: 'leadCount', header: 'Assigned Leads' },
    { key: 'convertedCount', header: 'Converted Customers' },
  ];

  const leadColumns = [
    { key: 'leadId', header: 'Lead #', render: (row) => `#${row.leadId}` },
    { key: 'contactName', header: 'Contact' },
    { key: 'contactEmail', header: 'Email' },
    {
      key: 'status',
      header: 'Status',
      render: (row) => (
        <StatusBadge variant={LEAD_STATUS_VARIANTS[row.status] || 'neutral'}>
          {row.status}
        </StatusBadge>
      ),
    },
    {
      key: 'assignedAgentName',
      header: 'Assigned Sales Agent',
      render: (row) => row.assignedAgentName || 'Unassigned',
    },
    {
      key: 'customerNumber',
      header: 'Customer #',
      render: (row) => row.customerNumber || '—',
    },
  ];

  const customerColumns = [
    { key: 'customerNumber', header: 'Customer #' },
    { key: 'fullName', header: 'Customer Name' },
    { key: 'email', header: 'Email' },
    { key: 'quoteNumber', header: 'Quote #' },
    { key: 'calculatedPremium', header: 'Premium' },
    { key: 'assignedAgentName', header: 'Sales Agent' },
  ];

  return (
    <section
      className="lf-card"
      style={{ marginTop: '1.25rem', backgroundColor: 'var(--bg-ivory)' }}
      aria-label="Campaign Relationships & Tracking"
    >
      <div style={{ marginBottom: '0.85rem' }}>
        <h4 style={{ margin: 0, color: 'var(--brand-navy)' }}>Campaign Relationships &amp; Tracking</h4>
        <p style={{ margin: '0.2rem 0 0', fontSize: '0.88rem', color: 'var(--text-muted)' }}>
          Assigned sales agents, associated leads, and converted customers linked to this campaign.
        </p>
      </div>

      {loading && <LoadingSpinner label="Loading campaign relationships..." />}
      {!loading && error && <AlertBanner variant="error" message={error} />}

      {!loading && !error && data && (
        <div style={{ display: 'grid', gap: '1.15rem' }}>
          <div style={{ display: 'flex', gap: '1.5rem', flexWrap: 'wrap' }}>
            <div>
              <div className="lf-label">Campaign Manager</div>
              <strong>{data.campaignManager?.fullName || '—'}</strong>{' '}
              <span style={{ color: 'var(--text-muted)', fontSize: '0.88rem' }}>
                ({data.campaignManager?.email || '—'})
              </span>
            </div>
            <div>
              <div className="lf-label">Assigned Agents / Leads / Customers</div>
              <strong>
                {data.assignedSalesAgents?.length ?? 0} / {data.leads?.length ?? 0} /{' '}
                {data.customers?.length ?? 0}
              </strong>
            </div>
          </div>

          <div>
            <h5 style={{ margin: '0 0 0.45rem', color: 'var(--brand-navy)' }}>Assigned Sales Agents</h5>
            <DataTable
              columns={agentColumns}
              rows={data.assignedSalesAgents || []}
              emptyMessage="No sales agents assigned to leads in this campaign yet."
            />
          </div>

          <div>
            <h5 style={{ margin: '0 0 0.45rem', color: 'var(--brand-navy)' }}>Associated Leads</h5>
            <DataTable
              columns={leadColumns}
              rows={data.leads || []}
              emptyMessage="No leads generated for this campaign yet."
            />
          </div>

          <div>
            <h5 style={{ margin: '0 0 0.45rem', color: 'var(--brand-navy)' }}>Converted Customers</h5>
            <DataTable
              columns={customerColumns}
              rows={data.customers || []}
              emptyMessage="No converted customers for this campaign yet."
            />
          </div>
        </div>
      )}
    </section>
  );
}
