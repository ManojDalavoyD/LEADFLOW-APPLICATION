import { useCallback, useEffect, useState } from 'react';
import { fetchCampaignManagerDashboardApi } from '../../api/dashboardApi';
import AlertBanner from '../../components/AlertBanner';
import DashboardCard from '../../components/DashboardCard';
import DataTable from '../../components/DataTable';
import StatusBadge from '../../components/StatusBadge';
import { CAMPAIGN_STATUS_VARIANTS, PRODUCT_BADGE_VARIANTS } from '../../types/constants';
import { getErrorMessage } from '../../utils/errorFormatter';

const CAMPAIGN_COLUMNS = [
  { key: 'campaignCode', header: 'Code' },
  { key: 'name', header: 'Campaign' },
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
    key: 'status',
    header: 'Status',
    render: (row) => (
      <StatusBadge variant={CAMPAIGN_STATUS_VARIANTS[row.status] || 'neutral'}>
        {row.status}
      </StatusBadge>
    ),
  },
  {
    key: 'csvAccepted',
    header: 'CSV (A/R/D)',
    render: (row) => `${row.csvAccepted}/${row.csvRejected}/${row.csvDuplicate}`,
  },
  {
    key: 'emailsSent',
    header: 'Email (S/D/B)',
    render: (row) => `${row.emailsSent}/${row.emailsDelivered}/${row.emailsBounced}`,
  },
  { key: 'uniqueClicks', header: 'Unique Clicks' },
  { key: 'validResponses', header: 'Valid Responses' },
  { key: 'leads', header: 'Leads' },
  { key: 'quotes', header: 'Quotes' },
  { key: 'conversions', header: 'Conversions' },
];

const AGENT_COLUMNS = [
  { key: 'agentName', header: 'Sales Agent' },
  { key: 'assignedLeads', header: 'Assigned Leads' },
  { key: 'convertedLeads', header: 'Converted Leads' },
  {
    key: 'conversionRate',
    header: 'Conversion Rate',
    render: (row) => `${row.conversionRate ?? 0}%`,
  },
];

export default function CampaignManagerDashboardPage() {
  const [data, setData] = useState(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState(null);

  const loadDashboard = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const response = await fetchCampaignManagerDashboardApi();
      setData(response);
    } catch (err) {
      setError(getErrorMessage(err, 'Unable to load campaign manager dashboard metrics.'));
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    loadDashboard();
  }, [loadDashboard]);

  return (
    <div style={{ display: 'grid', gap: '1.25rem' }}>
      <div className="lf-card">
        <div className="lf-card-header" style={{ display: 'flex', justifyContent: 'space-between' }}>
          <div>
            <h1 className="lf-page-title">Campaign Manager Dashboard</h1>
            <p className="lf-page-subtitle">
              Performance metrics scoped strictly to your own campaigns.
            </p>
          </div>
          <button
            type="button"
            className="lf-btn lf-btn-secondary"
            onClick={loadDashboard}
            disabled={loading}
          >
            Refresh
          </button>
        </div>

        {error && <AlertBanner variant="danger" message={error} />}

        {loading && !data ? (
          <div style={{ padding: '1rem 0', color: 'var(--text-muted)' }}>
            Loading campaign metrics...
          </div>
        ) : (
          <div
            style={{
              display: 'grid',
              gridTemplateColumns: 'repeat(auto-fit, minmax(180px, 1fr))',
              gap: '1rem',
              marginTop: '0.75rem',
            }}
          >
            <DashboardCard title="My Campaigns" value={data?.totalCampaigns} />
            <DashboardCard
              title="CSV Accepted"
              value={data?.csvAcceptedCount}
              subtitle={`Rejected: ${data?.csvRejectedCount ?? 0} | Dup: ${data?.csvDuplicateCount ?? 0}`}
            />
            <DashboardCard
              title="Emails Sent"
              value={data?.emailsSent}
              subtitle={`Delivered: ${data?.emailsDelivered ?? 0} | Bounced: ${data?.emailsBounced ?? 0}`}
            />
            <DashboardCard title="Unique Clicks" value={data?.uniqueClicks} />
            <DashboardCard title="Valid Responses" value={data?.validResponses} />
            <DashboardCard title="Leads" value={data?.totalLeads} />
            <DashboardCard title="Quotes" value={data?.totalQuotes} />
            <DashboardCard title="Conversions" value={data?.totalConversions} />
          </div>
        )}
      </div>

      <div className="lf-card">
        <h2 style={{ margin: '0 0 0.75rem 0', fontSize: '1.05rem', color: 'var(--brand-navy)' }}>
          My Campaigns Breakdown
        </h2>
        <DataTable
          columns={CAMPAIGN_COLUMNS}
          rows={data?.campaigns ?? []}
          emptyMessage="You have not created any campaigns yet."
        />
      </div>

      <div className="lf-card">
        <h2 style={{ margin: '0 0 0.75rem 0', fontSize: '1.05rem', color: 'var(--brand-navy)' }}>
          Sales Agent Performance (My Campaigns)
        </h2>
        <DataTable
          columns={AGENT_COLUMNS}
          rows={data?.agentPerformance ?? []}
          emptyMessage="No sales agent performance data yet."
        />
      </div>
    </div>
  );
}
