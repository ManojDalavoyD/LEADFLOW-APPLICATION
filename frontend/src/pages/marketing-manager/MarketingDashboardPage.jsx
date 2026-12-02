import { useCallback, useEffect, useState } from 'react';
import { fetchMarketingManagerDashboardApi } from '../../api/dashboardApi';
import AlertBanner from '../../components/AlertBanner';
import DashboardCard from '../../components/DashboardCard';
import DataTable from '../../components/DataTable';
import { getErrorMessage } from '../../utils/errorFormatter';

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

export default function MarketingDashboardPage() {
  const [data, setData] = useState(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState(null);

  const loadDashboard = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const response = await fetchMarketingManagerDashboardApi();
      setData(response);
    } catch (err) {
      setError(getErrorMessage(err, 'Unable to load marketing manager dashboard metrics.'));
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
            <h1 className="lf-page-title">Marketing Dashboard</h1>
            <p className="lf-page-subtitle">
              Department campaign funnel, response rates, conversions, and sales agent performance.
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
            Loading marketing metrics...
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
            <DashboardCard title="Campaigns" value={data?.totalCampaigns} />
            <DashboardCard title="Pending Approvals" value={data?.pendingApprovals} />
            <DashboardCard title="Contacts Imported" value={data?.contactsImported} />
            <DashboardCard
              title="Emails Sent"
              value={data?.emailsSent}
              subtitle={`Delivered: ${data?.emailsDelivered ?? 0} | Bounced: ${data?.emailsBounced ?? 0}`}
            />
            <DashboardCard
              title="Delivery Rate"
              value={`${data?.deliveryRate ?? 0}%`}
              subtitle={`Bounce Rate: ${data?.bounceRate ?? 0}%`}
            />
            <DashboardCard
              title="Unique Click Rate"
              value={`${data?.uniqueClickRate ?? 0}%`}
              subtitle={`Unique Clicks: ${data?.uniqueClicks ?? 0}`}
            />
            <DashboardCard
              title="Valid Responses"
              value={data?.validResponses}
              subtitle={`Response Rate: ${data?.responseRate ?? 0}%`}
            />
            <DashboardCard
              title="Leads"
              value={data?.totalLeads}
              subtitle={`Lead Gen Rate: ${data?.leadGenerationRate ?? 0}%`}
            />
            <DashboardCard title="Quotes" value={data?.totalQuotes} />
            <DashboardCard
              title="Conversions"
              value={data?.totalConversions}
              subtitle={`Conversion Rate: ${data?.conversionRate ?? 0}%`}
            />
          </div>
        )}
      </div>

      <div className="lf-card">
        <h2 style={{ margin: '0 0 0.75rem 0', fontSize: '1.05rem', color: 'var(--brand-navy)' }}>
          Sales Agent Performance
        </h2>
        <DataTable
          columns={AGENT_COLUMNS}
          rows={data?.agentPerformance ?? []}
          emptyMessage="No active sales agents found."
        />
      </div>
    </div>
  );
}
