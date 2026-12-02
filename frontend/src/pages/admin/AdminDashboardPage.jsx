import { useCallback, useEffect, useState } from 'react';
import { fetchAdminDashboardApi } from '../../api/dashboardApi';
import AlertBanner from '../../components/AlertBanner';
import DashboardCard from '../../components/DashboardCard';
import DataTable from '../../components/DataTable';
import StatusBadge from '../../components/StatusBadge';
import { getErrorMessage } from '../../utils/errorFormatter';

const ACTIVITY_COLUMNS = [
  { key: 'campaignName', header: 'Campaign' },
  {
    key: 'eventType',
    header: 'Event',
    render: (row) => <StatusBadge variant="info">{row.eventType}</StatusBadge>,
  },
  { key: 'eventSource', header: 'Source' },
  { key: 'eventReference', header: 'Reference' },
  {
    key: 'occurredAt',
    header: 'Occurred At',
    render: (row) => (row.occurredAt ? new Date(row.occurredAt).toLocaleString() : '—'),
  },
];

export default function AdminDashboardPage() {
  const [data, setData] = useState(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState(null);

  const loadDashboard = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const response = await fetchAdminDashboardApi();
      setData(response);
    } catch (err) {
      setError(getErrorMessage(err, 'Unable to load admin dashboard metrics.'));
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
            <h1 className="lf-page-title">Admin Dashboard</h1>
            <p className="lf-page-subtitle">
              Platform-wide users, campaigns, leads, quotes, conversions, and campaign activity.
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
            Loading dashboard metrics...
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
            <DashboardCard title="Total Users" value={data?.totalUsers} />
            <DashboardCard title="Active Users" value={data?.activeUsers} />
            <DashboardCard title="Total Campaigns" value={data?.totalCampaigns} />
            <DashboardCard title="Total Leads" value={data?.totalLeads} />
            <DashboardCard title="Total Quotes" value={data?.totalQuotes} />
            <DashboardCard title="Total Conversions" value={data?.totalConversions} />
          </div>
        )}
      </div>

      <div className="lf-card">
        <h2 style={{ margin: '0 0 0.75rem 0', fontSize: '1.05rem', color: 'var(--brand-navy)' }}>
          Recent Campaign Activity
        </h2>
        <DataTable
          columns={ACTIVITY_COLUMNS}
          rows={data?.recentCampaignActivity ?? []}
          emptyMessage="No campaign activity recorded yet."
        />
      </div>
    </div>
  );
}
