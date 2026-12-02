import { useCallback, useEffect, useState } from 'react';
import { fetchAssignedCampaignsApi } from '../../api/campaignsApi';
import { fetchSalesAgentDashboardApi } from '../../api/dashboardApi';
import { fetchLeadByIdApi, fetchLeadsApi } from '../../api/leadsApi';
import AlertBanner from '../../components/AlertBanner';
import DashboardCard from '../../components/DashboardCard';
import DataTable from '../../components/DataTable';
import LeadDetailPanel from '../../components/LeadDetailPanel';
import LoadingSpinner from '../../components/LoadingSpinner';
import Pagination from '../../components/Pagination';
import StatusBadge from '../../components/StatusBadge';
import { useAuth } from '../../hooks/useAuth';
import {
  LEAD_STATUSES,
  LEAD_STATUS_VARIANTS,
  PRODUCT_BADGE_VARIANTS,
  PRODUCTS,
  ROLES,
} from '../../types/constants';
import { getErrorMessage } from '../../utils/errorFormatter';

export default function LeadsPage() {
  const { user } = useAuth();
  const isSalesAgent = user?.role === ROLES.SALES_AGENT;
  const isOversightRole = user?.role === ROLES.ADMIN || user?.role === ROLES.MARKETING_MANAGER;

  const [leadsPage, setLeadsPage] = useState({
    items: [],
    page: 0,
    totalPages: 0,
    totalItems: 0,
  });
  const [unassignedPage, setUnassignedPage] = useState({
    items: [],
    totalItems: 0,
  });

  const [searchInput, setSearchInput] = useState('');
  const [searchQuery, setSearchQuery] = useState('');
  const [statusFilter, setStatusFilter] = useState('');
  const [productFilter, setProductFilter] = useState('');
  const [unassignedOnly, setUnassignedOnly] = useState(false);
  const [page, setPage] = useState(0);

  const [loading, setLoading] = useState(true);
  const [loadError, setLoadError] = useState('');
  const [selectedLead, setSelectedLead] = useState(null);
  const [detailLoading, setDetailLoading] = useState(false);
  const [detailError, setDetailError] = useState('');
  const [agentDashboard, setAgentDashboard] = useState(null);
  const [assignedCampaigns, setAssignedCampaigns] = useState([]);

  const loadLeads = useCallback(async () => {
    setLoading(true);
    setLoadError('');
    try {
      const params = { page, size: 10 };
      if (statusFilter) {
        params.status = statusFilter;
      }
      if (productFilter) {
        params.productCode = productFilter;
      }
      if (searchQuery) {
        params.search = searchQuery;
      }
      if (isOversightRole && unassignedOnly) {
        params.unassignedOnly = true;
      }
      const data = await fetchLeadsApi(params);
      setLeadsPage(data);
    } catch (err) {
      setLoadError(getErrorMessage(err, 'Unable to load leads.'));
    } finally {
      setLoading(false);
    }
  }, [page, statusFilter, productFilter, searchQuery, isOversightRole, unassignedOnly]);

  const loadUnassignedExceptions = useCallback(async () => {
    if (!isOversightRole) {
      return;
    }
    try {
      const data = await fetchLeadsApi({ unassignedOnly: true, page: 0, size: 5 });
      setUnassignedPage(data);
    } catch {
      setUnassignedPage({ items: [], totalItems: 0 });
    }
  }, [isOversightRole]);

  useEffect(() => {
    loadLeads();
  }, [loadLeads]);

  useEffect(() => {
    loadUnassignedExceptions();
  }, [loadUnassignedExceptions]);

  useEffect(() => {
    if (!isSalesAgent) {
      return;
    }
    fetchSalesAgentDashboardApi()
      .then((data) => setAgentDashboard(data))
      .catch(() => setAgentDashboard(null));
    fetchAssignedCampaignsApi()
      .then((data) => setAssignedCampaigns(Array.isArray(data) ? data : []))
      .catch(() => setAssignedCampaigns([]));
  }, [isSalesAgent]);

  const handleSearchSubmit = (event) => {
    event.preventDefault();
    setPage(0);
    setSearchQuery(searchInput.trim());
  };

  const handleClearFilters = () => {
    setSearchInput('');
    setSearchQuery('');
    setStatusFilter('');
    setProductFilter('');
    setUnassignedOnly(false);
    setPage(0);
  };

  const handleViewDetail = async (leadId) => {
    setDetailLoading(true);
    setDetailError('');
    try {
      const detail = await fetchLeadByIdApi(leadId);
      setSelectedLead(detail);
    } catch (err) {
      setDetailError(getErrorMessage(err, 'Unable to load lead details.'));
    } finally {
      setDetailLoading(false);
    }
  };

  const items = leadsPage.items || [];
  const newCount = items.filter((lead) => lead.status === 'NEW').length;
  const activePipelineCount = items.filter(
    (lead) => lead.status === 'CONTACTED' || lead.status === 'QUOTED'
  ).length;
  const convertedCount = items.filter((lead) => lead.status === 'CONVERTED').length;

  const columns = [
    {
      key: 'contactName',
      header: 'Customer',
      render: (row) => (
        <div>
          <div style={{ fontWeight: 600 }}>{row.contactName}</div>
          <div style={{ fontSize: '0.82rem', color: 'var(--text-muted)' }}>
            {row.contactEmail} • {row.contactPhone}
          </div>
        </div>
      ),
    },
    {
      key: 'campaignCode',
      header: 'Campaign',
      render: (row) => (row.campaignCode ? `${row.campaignCode}` : 'Direct'),
    },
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
        <StatusBadge variant={LEAD_STATUS_VARIANTS[row.status] || 'neutral'}>
          {row.status}
        </StatusBadge>
      ),
    },
    {
      key: 'assignedAgentName',
      header: 'Assigned Agent',
      render: (row) =>
        row.assignedAgentName ? (
          row.assignedAgentName
        ) : (
          <StatusBadge variant="warning">UNASSIGNED</StatusBadge>
        ),
    },
    {
      key: 'actions',
      header: 'Actions',
      render: (row) => (
        <button
          type="button"
          className="lf-btn lf-btn-secondary"
          onClick={() => handleViewDetail(row.id)}
        >
          View Details
        </button>
      ),
    },
  ];

  return (
    <div style={{ display: 'grid', gap: '1.25rem' }}>
      <section className="lf-card">
        <h2 className="lf-page-title">
          {isSalesAgent ? 'Sales Agent Workspace' : 'Leads & Exception Overview'}
        </h2>
        <p style={{ margin: '0.35rem 0 0', color: 'var(--text-muted)' }}>
          {isSalesAgent
            ? 'Review your assigned leads, filter by pipeline status, and inspect customer activity.'
            : 'Monitor all leads across campaigns and inspect unassigned exception leads.'}
        </p>
      </section>

      {isSalesAgent && agentDashboard ? (
        <section
          style={{
            display: 'grid',
            gridTemplateColumns: 'repeat(auto-fit, minmax(160px, 1fr))',
            gap: '1rem',
          }}
        >
          <DashboardCard title="Assigned Leads" value={agentDashboard.assignedLeads} />
          <DashboardCard title="New" value={agentDashboard.newLeads} />
          <DashboardCard title="Contacted" value={agentDashboard.contactedLeads} />
          <DashboardCard title="Quotes Generated" value={agentDashboard.quotesGenerated} />
          <DashboardCard title="Converted" value={agentDashboard.convertedLeads} />
          <DashboardCard title="Lost" value={agentDashboard.lostLeads} />
          <DashboardCard title="Conversion Rate" value={`${agentDashboard.conversionRate ?? 0}%`} />
        </section>
      ) : (
        <section
          style={{
            display: 'grid',
            gridTemplateColumns: 'repeat(auto-fit, minmax(180px, 1fr))',
            gap: '1rem',
          }}
        >
          <div className="lf-card">
            <div style={{ fontSize: '0.85rem', color: 'var(--text-muted)' }}>Total Leads</div>
            <div style={{ fontSize: '1.6rem', fontWeight: 700, color: 'var(--brand-navy)' }}>
              {leadsPage.totalItems ?? 0}
            </div>
          </div>
          <div className="lf-card">
            <div style={{ fontSize: '0.85rem', color: 'var(--text-muted)' }}>New (Page)</div>
            <div style={{ fontSize: '1.6rem', fontWeight: 700, color: 'var(--brand-navy)' }}>
              {newCount}
            </div>
          </div>
          <div className="lf-card">
            <div style={{ fontSize: '0.85rem', color: 'var(--text-muted)' }}>
              Contacted / Quoted (Page)
            </div>
            <div style={{ fontSize: '1.6rem', fontWeight: 700, color: 'var(--brand-navy)' }}>
              {activePipelineCount}
            </div>
          </div>
          <div className="lf-card">
            <div style={{ fontSize: '0.85rem', color: 'var(--text-muted)' }}>
              {isOversightRole ? 'Unassigned Exceptions' : 'Converted (Page)'}
            </div>
            <div style={{ fontSize: '1.6rem', fontWeight: 700, color: 'var(--brand-navy)' }}>
              {isOversightRole ? unassignedPage.totalItems ?? 0 : convertedCount}
            </div>
          </div>
        </section>
      )}

      {isSalesAgent && assignedCampaigns.length > 0 && (
        <section className="lf-card" aria-label="My Assigned Campaigns">
          <h2 style={{ margin: '0 0 0.75rem 0', fontSize: '1.05rem', color: 'var(--brand-navy)' }}>
            My Assigned Campaigns &amp; Customers
          </h2>
          <div style={{ display: 'grid', gap: '0.85rem' }}>
            {assignedCampaigns.map((camp) => (
              <div
                key={camp.campaignId}
                style={{
                  padding: '0.75rem',
                  borderRadius: '8px',
                  border: '1px solid var(--border-subtle, #dce5f0)',
                  background: 'var(--bg-ivory)',
                }}
              >
                <div
                  style={{
                    display: 'flex',
                    justifyContent: 'space-between',
                    flexWrap: 'wrap',
                    gap: '0.5rem',
                    marginBottom: '0.45rem',
                  }}
                >
                  <div>
                    <strong>{camp.campaignName}</strong> ({camp.campaignCode}) &middot;{' '}
                    <StatusBadge variant={PRODUCT_BADGE_VARIANTS[camp.productCode] || 'neutral'}>
                      {camp.productCode}
                    </StatusBadge>
                  </div>
                  <div style={{ fontSize: '0.86rem', color: 'var(--text-muted)' }}>
                    Campaign Manager: <strong>{camp.campaignManagerName}</strong> (
                    {camp.campaignManagerEmail}) &middot; Leads: <strong>{camp.leadCount}</strong>{' '}
                    &middot; Converted: <strong>{camp.convertedCount}</strong>
                  </div>
                </div>
                <DataTable
                  columns={[
                    { key: 'fullName', header: 'Customer / Lead' },
                    { key: 'email', header: 'Email' },
                    {
                      key: 'leadStatus',
                      header: 'Lead Status',
                      render: (row) => (
                        <StatusBadge variant={LEAD_STATUS_VARIANTS[row.leadStatus] || 'neutral'}>
                          {row.leadStatus}
                        </StatusBadge>
                      ),
                    },
                    {
                      key: 'customerNumber',
                      header: 'Customer #',
                      render: (row) => row.customerNumber || '—',
                    },
                    {
                      key: 'actions',
                      header: 'Actions',
                      render: (row) => (
                        <button
                          type="button"
                          className="lf-btn lf-btn-secondary"
                          onClick={() => handleViewDetail(row.leadId)}
                        >
                          View Details
                        </button>
                      ),
                    },
                  ]}
                  rows={camp.leadsAndCustomers || []}
                />
              </div>
            ))}
          </div>
        </section>
      )}

      {isSalesAgent && (agentDashboard?.recentFollowUps?.length ?? 0) > 0 && (
        <section className="lf-card">
          <h2 style={{ margin: '0 0 0.75rem 0', fontSize: '1.05rem', color: 'var(--brand-navy)' }}>
            Recent Follow-Ups
          </h2>
          <DataTable
            columns={[
              { key: 'contactName', header: 'Customer' },
              { key: 'activityType', header: 'Type' },
              { key: 'description', header: 'Notes' },
              {
                key: 'createdAt',
                header: 'Logged At',
                render: (row) => (row.createdAt ? new Date(row.createdAt).toLocaleString() : '—'),
              },
            ]}
            rows={agentDashboard.recentFollowUps}
          />
        </section>
      )}

      {isOversightRole && (unassignedPage.totalItems ?? 0) > 0 && (
        <section className="lf-card">
          <div
            style={{
              display: 'flex',
              justifyContent: 'space-between',
              alignItems: 'center',
              marginBottom: '0.75rem',
            }}
          >
            <h3 style={{ margin: 0, color: 'var(--brand-navy)' }}>
              Unassigned Leads Exception List ({unassignedPage.totalItems})
            </h3>
            <button
              type="button"
              className="lf-btn lf-btn-secondary"
              onClick={() => {
                setPage(0);
                setUnassignedOnly((prev) => !prev);
              }}
            >
              {unassignedOnly ? 'Show All Leads' : 'Filter Unassigned Only'}
            </button>
          </div>
          <DataTable columns={columns} rows={unassignedPage.items || []} />
        </section>
      )}

      <section className="lf-card">
        <form
          onSubmit={handleSearchSubmit}
          style={{
            display: 'flex',
            flexWrap: 'wrap',
            gap: '0.75rem',
            alignItems: 'flex-end',
            marginBottom: '1rem',
          }}
        >
          <div className="lf-field" style={{ flex: '1 1 220px', marginBottom: 0 }}>
            <label className="lf-label" htmlFor="lead-search">
              Search Leads
            </label>
            <input
              id="lead-search"
              className="lf-input"
              type="text"
              value={searchInput}
              onChange={(e) => setSearchInput(e.target.value)}
              placeholder="Customer name, email, phone, or campaign code"
            />
          </div>

          <div className="lf-field" style={{ minWidth: '160px', marginBottom: 0 }}>
            <label className="lf-label" htmlFor="lead-status-filter">
              Status
            </label>
            <select
              id="lead-status-filter"
              className="lf-input"
              value={statusFilter}
              onChange={(e) => {
                setPage(0);
                setStatusFilter(e.target.value);
              }}
            >
              <option value="">All Statuses</option>
              {LEAD_STATUSES.map((status) => (
                <option key={status} value={status}>
                  {status}
                </option>
              ))}
            </select>
          </div>

          <div className="lf-field" style={{ minWidth: '150px', marginBottom: 0 }}>
            <label className="lf-label" htmlFor="lead-product-filter">
              Product
            </label>
            <select
              id="lead-product-filter"
              className="lf-input"
              value={productFilter}
              onChange={(e) => {
                setPage(0);
                setProductFilter(e.target.value);
              }}
            >
              <option value="">All Products</option>
              {PRODUCTS.map((product) => (
                <option key={product} value={product}>
                  {product}
                </option>
              ))}
            </select>
          </div>

          <button type="submit" className="lf-btn lf-btn-primary">
            Apply
          </button>
          <button type="button" className="lf-btn lf-btn-secondary" onClick={handleClearFilters}>
            Reset
          </button>
        </form>

        {loadError && <AlertBanner variant="danger" message={loadError} />}

        {loading ? (
          <LoadingSpinner label="Loading leads..." />
        ) : (
          <>
            <DataTable
              columns={columns}
              rows={items}
              emptyMessage="No leads match the current filters."
            />
            <Pagination
              page={leadsPage.page ?? 0}
              totalPages={leadsPage.totalPages ?? 0}
              onPageChange={setPage}
            />
          </>
        )}
      </section>

      {(detailLoading || detailError || selectedLead) && (
        <div
          role="dialog"
          aria-modal="true"
          aria-label="Lead and Customer Details"
          onClick={(e) => {
            if (e.target === e.currentTarget && !detailLoading) {
              setSelectedLead(null);
              setDetailError('');
            }
          }}
          style={{
            position: 'fixed',
            inset: 0,
            backgroundColor: 'rgba(15, 23, 42, 0.55)',
            zIndex: 1000,
            display: 'flex',
            alignItems: 'center',
            justifyContent: 'center',
            padding: '1.25rem',
          }}
        >
          <div
            className="lf-card"
            style={{
              width: '100%',
              maxWidth: '880px',
              maxHeight: '90vh',
              overflowY: 'auto',
              boxShadow: '0 20px 50px rgba(15, 23, 42, 0.28)',
            }}
          >
            {detailLoading && <LoadingSpinner label="Loading lead details..." />}
            {detailError && (
              <div style={{ display: 'grid', gap: '0.75rem' }}>
                <AlertBanner variant="danger" message={detailError} />
                <div style={{ display: 'flex', justifyContent: 'flex-end' }}>
                  <button
                    type="button"
                    className="lf-btn lf-btn-secondary"
                    onClick={() => setDetailError('')}
                  >
                    Close
                  </button>
                </div>
              </div>
            )}
            {selectedLead && !detailLoading && (
              <LeadDetailPanel
                lead={selectedLead}
                canManage={isSalesAgent}
                onClose={() => {
                  setSelectedLead(null);
                  setDetailError('');
                }}
                onLeadUpdated={async (updatedLead) => {
                  setSelectedLead(updatedLead);
                  await loadLeads();
                }}
              />
            )}
          </div>
        </div>
      )}
    </div>
  );
}
