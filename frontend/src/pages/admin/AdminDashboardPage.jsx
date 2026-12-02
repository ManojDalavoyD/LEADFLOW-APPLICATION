import { useCallback, useEffect, useState } from 'react';
import { fetchAuditLogsApi } from '../../api/auditApi';
import { fetchAdminDashboardApi } from '../../api/dashboardApi';
import AlertBanner from '../../components/AlertBanner';
import DashboardCard from '../../components/DashboardCard';
import DataTable from '../../components/DataTable';
import Pagination from '../../components/Pagination';
import StatusBadge from '../../components/StatusBadge';
import { getErrorMessage } from '../../utils/errorFormatter';

function formatJsonDiff(value) {
  if (!value || Object.keys(value).length === 0) {
    return '—';
  }
  return JSON.stringify(value);
}

const AUDIT_COLUMNS = [
  {
    key: 'createdAt',
    header: 'Timestamp',
    render: (row) => (row.createdAt ? new Date(row.createdAt).toLocaleString() : '—'),
  },
  {
    key: 'actorName',
    header: 'Actor',
    render: (row) => row.actorName || (row.actorUserId != null ? `User #${row.actorUserId}` : 'System'),
  },
  {
    key: 'entityType',
    header: 'Entity',
    render: (row) => `${row.entityType} #${row.entityId}`,
  },
  {
    key: 'action',
    header: 'Action',
    render: (row) => <StatusBadge variant="neutral">{row.action}</StatusBadge>,
  },
  {
    key: 'oldValues',
    header: 'Before',
    render: (row) => (
      <code style={{ fontSize: '0.78rem', wordBreak: 'break-word' }}>
        {formatJsonDiff(row.oldValues)}
      </code>
    ),
  },
  {
    key: 'newValues',
    header: 'After',
    render: (row) => (
      <code style={{ fontSize: '0.78rem', wordBreak: 'break-word' }}>
        {formatJsonDiff(row.newValues)}
      </code>
    ),
  },
];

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

  const [auditFilters, setAuditFilters] = useState({
    entityType: '',
    action: '',
    actorUserId: '',
    fromDate: '',
    toDate: '',
  });
  const [appliedFilters, setAppliedFilters] = useState({});
  const [auditPage, setAuditPage] = useState(0);
  const [auditData, setAuditData] = useState({
    items: [],
    page: 0,
    totalPages: 0,
    totalItems: 0,
  });
  const [auditLoading, setAuditLoading] = useState(false);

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

  const loadAuditLogs = useCallback(async () => {
    setAuditLoading(true);
    try {
      const params = { page: auditPage, size: 10, ...appliedFilters };
      const response = await fetchAuditLogsApi(params);
      if (response && Array.isArray(response.items)) {
        setAuditData(response);
      }
    } catch {
      setAuditData({ items: [], page: 0, totalPages: 0, totalItems: 0 });
    } finally {
      setAuditLoading(false);
    }
  }, [auditPage, appliedFilters]);

  useEffect(() => {
    loadDashboard();
  }, [loadDashboard]);

  useEffect(() => {
    loadAuditLogs();
  }, [loadAuditLogs]);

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

      <div className="lf-card" style={{ display: 'grid', gap: '0.85rem' }}>
        <h2 style={{ margin: 0, fontSize: '1.05rem', color: 'var(--brand-navy)' }}>
          Audit Log Viewer
        </h2>
        <form
          onSubmit={(e) => {
            e.preventDefault();
            const next = {};
            if (auditFilters.entityType.trim()) next.entityType = auditFilters.entityType.trim();
            if (auditFilters.action.trim()) next.action = auditFilters.action.trim();
            if (auditFilters.actorUserId.trim()) next.actorUserId = Number(auditFilters.actorUserId);
            if (auditFilters.fromDate) next.fromDate = auditFilters.fromDate;
            if (auditFilters.toDate) next.toDate = auditFilters.toDate;
            setAuditPage(0);
            setAppliedFilters(next);
          }}
          style={{ display: 'flex', flexWrap: 'wrap', gap: '0.65rem', alignItems: 'flex-end' }}
        >
          <div className="lf-field" style={{ minWidth: '140px', marginBottom: 0 }}>
            <label className="lf-label" htmlFor="audit-entity-type">
              Entity Type
            </label>
            <input
              id="audit-entity-type"
              className="lf-input"
              type="text"
              value={auditFilters.entityType}
              onChange={(e) =>
                setAuditFilters((prev) => ({ ...prev, entityType: e.target.value }))
              }
              placeholder="e.g. QUOTE"
            />
          </div>
          <div className="lf-field" style={{ minWidth: '160px', marginBottom: 0 }}>
            <label className="lf-label" htmlFor="audit-action">
              Action
            </label>
            <input
              id="audit-action"
              className="lf-input"
              type="text"
              value={auditFilters.action}
              onChange={(e) => setAuditFilters((prev) => ({ ...prev, action: e.target.value }))}
              placeholder="e.g. QUOTE_GENERATED"
            />
          </div>
          <div className="lf-field" style={{ minWidth: '120px', marginBottom: 0 }}>
            <label className="lf-label" htmlFor="audit-actor-id">
              Actor ID
            </label>
            <input
              id="audit-actor-id"
              className="lf-input"
              type="number"
              value={auditFilters.actorUserId}
              onChange={(e) =>
                setAuditFilters((prev) => ({ ...prev, actorUserId: e.target.value }))
              }
              placeholder="User ID"
            />
          </div>
          <div className="lf-field" style={{ minWidth: '140px', marginBottom: 0 }}>
            <label className="lf-label" htmlFor="audit-from-date">
              From Date
            </label>
            <input
              id="audit-from-date"
              className="lf-input"
              type="date"
              value={auditFilters.fromDate}
              onChange={(e) => setAuditFilters((prev) => ({ ...prev, fromDate: e.target.value }))}
            />
          </div>
          <div className="lf-field" style={{ minWidth: '140px', marginBottom: 0 }}>
            <label className="lf-label" htmlFor="audit-to-date">
              To Date
            </label>
            <input
              id="audit-to-date"
              className="lf-input"
              type="date"
              value={auditFilters.toDate}
              onChange={(e) => setAuditFilters((prev) => ({ ...prev, toDate: e.target.value }))}
            />
          </div>
          <button type="submit" className="lf-btn lf-btn-primary" disabled={auditLoading}>
            Filter Logs
          </button>
          <button
            type="button"
            className="lf-btn lf-btn-secondary"
            onClick={() => {
              setAuditFilters({
                entityType: '',
                action: '',
                actorUserId: '',
                fromDate: '',
                toDate: '',
              });
              setAuditPage(0);
              setAppliedFilters({});
            }}
          >
            Clear
          </button>
        </form>

        <DataTable
          columns={AUDIT_COLUMNS}
          rows={auditData.items ?? []}
          emptyMessage="No audit log entries match the current filters."
        />
        <Pagination
          page={auditData.page ?? 0}
          totalPages={auditData.totalPages ?? 0}
          onPageChange={setAuditPage}
        />
      </div>
    </div>
  );
}
