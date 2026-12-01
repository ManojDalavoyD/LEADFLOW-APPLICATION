import { useCallback, useEffect, useState } from 'react';
import {
  activateCampaignApi,
  approveCampaignApi,
  cancelCampaignApi,
  createCampaignApi,
  fetchCampaignByIdApi,
  fetchCampaignsApi,
  fetchProductsApi,
  rejectCampaignApi,
  requestCampaignChangesApi,
  sendCampaignEmailsApi,
  submitCampaignApi,
  updateCampaignApi,
} from '../../api/campaignsApi';
import AlertBanner from '../../components/AlertBanner';
import CampaignDetailPanel from '../../components/CampaignDetailPanel';
import CampaignForm from '../../components/CampaignForm';
import DataTable from '../../components/DataTable';
import LoadingSpinner from '../../components/LoadingSpinner';
import Pagination from '../../components/Pagination';
import StatusBadge from '../../components/StatusBadge';
import { useAuth } from '../../hooks/useAuth';
import {
  CAMPAIGN_STATUSES,
  CAMPAIGN_STATUS_VARIANTS,
  EDITABLE_CAMPAIGN_STATUSES,
  PRODUCTS,
  ROLES,
} from '../../types/constants';
import { getErrorMessage } from '../../utils/errorFormatter';

export default function CampaignsPage() {
  const { user } = useAuth();
  const isCampaignManager = user?.role === ROLES.CAMPAIGN_MANAGER;

  const [campaignsPage, setCampaignsPage] = useState({
    items: [],
    page: 0,
    totalPages: 0,
    totalItems: 0,
  });
  const [products, setProducts] = useState([]);
  const [searchInput, setSearchInput] = useState('');
  const [searchQuery, setSearchQuery] = useState('');
  const [statusFilter, setStatusFilter] = useState('');
  const [productFilter, setProductFilter] = useState('');
  const [page, setPage] = useState(0);

  const [loading, setLoading] = useState(true);
  const [loadError, setLoadError] = useState('');
  const [feedback, setFeedback] = useState(null);

  const [showCreateForm, setShowCreateForm] = useState(false);
  const [editingCampaign, setEditingCampaign] = useState(null);
  const [selectedCampaign, setSelectedCampaign] = useState(null);
  const [detailLoading, setDetailLoading] = useState(false);

  const loadProducts = useCallback(async () => {
    try {
      const data = await fetchProductsApi();
      setProducts(Array.isArray(data) ? data : []);
    } catch {
      setProducts([]);
    }
  }, []);

  const loadCampaigns = useCallback(async () => {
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
      const data = await fetchCampaignsApi(params);
      setCampaignsPage(data);
    } catch (err) {
      setLoadError(getErrorMessage(err, 'Unable to load campaigns.'));
    } finally {
      setLoading(false);
    }
  }, [page, statusFilter, productFilter, searchQuery]);

  useEffect(() => {
    loadProducts();
  }, [loadProducts]);

  useEffect(() => {
    loadCampaigns();
  }, [loadCampaigns]);

  const handleSearchSubmit = (event) => {
    event.preventDefault();
    setPage(0);
    setSearchQuery(searchInput.trim());
  };

  const handleCreateSubmit = async (values) => {
    setFeedback(null);
    try {
      const created = await createCampaignApi({
        name: values.name,
        productCode: values.productCode,
        budget: Number(values.budget),
        startDate: values.startDate,
        endDate: values.endDate,
        description: values.description || null,
      });
      setShowCreateForm(false);
      setSelectedCampaign(created);
      setFeedback({ variant: 'success', text: `Created campaign ${created.campaignCode}.` });
      await loadCampaigns();
    } catch (err) {
      setFeedback({ variant: 'error', text: getErrorMessage(err, 'Failed to create campaign.') });
    }
  };

  const handleEditSubmit = async (values) => {
    if (!editingCampaign) {
      return;
    }
    setFeedback(null);
    try {
      const updated = await updateCampaignApi(editingCampaign.id, {
        name: values.name,
        productCode: values.productCode,
        budget: Number(values.budget),
        startDate: values.startDate,
        endDate: values.endDate,
        description: values.description || null,
      });
      setEditingCampaign(null);
      setSelectedCampaign(updated);
      setFeedback({ variant: 'success', text: `Updated campaign ${updated.campaignCode}.` });
      await loadCampaigns();
    } catch (err) {
      setFeedback({ variant: 'error', text: getErrorMessage(err, 'Failed to update campaign.') });
    }
  };

  const handleViewDetail = async (row) => {
    setDetailLoading(true);
    setFeedback(null);
    try {
      const detail = await fetchCampaignByIdApi(row.id);
      setSelectedCampaign(detail);
      setEditingCampaign(null);
      setShowCreateForm(false);
    } catch (err) {
      setFeedback({ variant: 'error', text: getErrorMessage(err, 'Unable to load campaign details.') });
    } finally {
      setDetailLoading(false);
    }
  };

  const handleStartEdit = (campaign) => {
    setEditingCampaign(campaign);
    setShowCreateForm(false);
    setSelectedCampaign(null);
  };

  const handleWorkflowAction = async (action, campaignId, reason) => {
    setFeedback(null);
    try {
      let updated;
      if (action === 'submit') {
        updated = await submitCampaignApi(campaignId);
      } else if (action === 'approve') {
        updated = await approveCampaignApi(campaignId);
      } else if (action === 'reject') {
        updated = await rejectCampaignApi(campaignId, reason);
      } else if (action === 'request-changes') {
        updated = await requestCampaignChangesApi(campaignId, reason);
      } else if (action === 'activate') {
        updated = await activateCampaignApi(campaignId);
      } else if (action === 'cancel') {
        updated = await cancelCampaignApi(campaignId);
      } else if (action === 'send') {
        const result = await sendCampaignEmailsApi(campaignId);
        setFeedback({
          variant: 'success',
          text: `Dispatched ${result.sentCount} of ${result.eligibleCount} eligible emails (${result.failedCount} failed).`,
        });
        await loadCampaigns();
        return;
      }
      if (updated) {
        setSelectedCampaign(updated);
        setFeedback({
          variant: 'success',
          text: `Campaign ${updated.campaignCode} is now ${updated.status}.`,
        });
        await loadCampaigns();
      }
    } catch (err) {
      setFeedback({ variant: 'error', text: getErrorMessage(err, 'Failed to update campaign status.') });
    }
  };

  const columns = [
    { key: 'campaignCode', header: 'Code' },
    { key: 'name', header: 'Name' },
    { key: 'productCode', header: 'Product' },
    {
      key: 'budget',
      header: 'Budget',
      render: (row) => `INR ${Number(row.budget).toLocaleString()}`,
    },
    {
      key: 'dates',
      header: 'Schedule',
      render: (row) => `${row.startDate} → ${row.endDate}`,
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
      key: 'actions',
      header: 'Actions',
      render: (row) => {
        const canEditRow =
          isCampaignManager &&
          row.createdById === user?.id &&
          EDITABLE_CAMPAIGN_STATUSES.includes(row.status);
        return (
          <div style={{ display: 'flex', gap: '0.5rem' }}>
            <button
              type="button"
              className="lf-btn lf-btn-secondary"
              onClick={() => handleViewDetail(row)}
            >
              View
            </button>
            {canEditRow && (
              <button
                type="button"
                className="lf-btn lf-btn-primary"
                onClick={() => handleStartEdit(row)}
              >
                Edit
              </button>
            )}
          </div>
        );
      },
    },
  ];

  return (
    <div className="lf-grid" style={{ gap: '1.5rem' }}>
      <section className="lf-card">
        <div
          style={{
            display: 'flex',
            justifyContent: 'space-between',
            alignItems: 'center',
            gap: '1rem',
            flexWrap: 'wrap',
          }}
        >
          <div>
            <h2 style={{ margin: 0, color: 'var(--brand-navy)' }}>Campaign Management</h2>
            <p style={{ margin: '0.3rem 0 0', color: 'var(--text-muted)' }}>
              {isCampaignManager
                ? 'Create insurance campaigns, edit drafts or requested changes, and track approval status.'
                : 'Review department campaigns, filter by status or product, and inspect feedback history.'}
            </p>
          </div>
          {isCampaignManager && (
            <button
              type="button"
              className="lf-btn lf-btn-primary"
              onClick={() => {
                setShowCreateForm((prev) => !prev);
                setEditingCampaign(null);
              }}
            >
              {showCreateForm ? 'Close Form' : 'New Campaign'}
            </button>
          )}
        </div>

        {feedback && (
          <div style={{ marginTop: '1rem' }}>
            <AlertBanner variant={feedback.variant} message={feedback.text} />
          </div>
        )}
      </section>

      {isCampaignManager && showCreateForm && (
        <section className="lf-card" aria-label="Create Campaign">
          <h3 style={{ marginTop: 0, color: 'var(--brand-navy)' }}>Create New Campaign</h3>
          <CampaignForm
            products={products}
            onSubmit={handleCreateSubmit}
            onCancel={() => setShowCreateForm(false)}
          />
        </section>
      )}

      {isCampaignManager && editingCampaign && (
        <section className="lf-card" aria-label="Edit Campaign">
          <h3 style={{ marginTop: 0, color: 'var(--brand-navy)' }}>
            Edit Campaign ({editingCampaign.campaignCode})
          </h3>
          <CampaignForm
            products={products}
            initialCampaign={editingCampaign}
            onSubmit={handleEditSubmit}
            onCancel={() => setEditingCampaign(null)}
          />
        </section>
      )}

      {detailLoading && <LoadingSpinner label="Loading campaign details..." />}

      {!detailLoading && selectedCampaign && (
        <CampaignDetailPanel
          campaign={selectedCampaign}
          currentUser={user}
          canEdit={isCampaignManager && selectedCampaign.createdById === user?.id}
          onEdit={handleStartEdit}
          onClose={() => setSelectedCampaign(null)}
          onWorkflowAction={handleWorkflowAction}
        />
      )}

      <section className="lf-card">
        <form
          onSubmit={handleSearchSubmit}
          style={{
            display: 'flex',
            gap: '0.75rem',
            flexWrap: 'wrap',
            alignItems: 'flex-end',
            marginBottom: '1rem',
          }}
        >
          <div className="lf-field" style={{ flex: '1 1 220px' }}>
            <label htmlFor="campaign-search" className="lf-label">Search</label>
            <input
              id="campaign-search"
              className="lf-input"
              placeholder="Search by name or code"
              value={searchInput}
              onChange={(e) => setSearchInput(e.target.value)}
            />
          </div>

          <div className="lf-field" style={{ minWidth: '170px' }}>
            <label htmlFor="campaign-status-filter" className="lf-label">Status</label>
            <select
              id="campaign-status-filter"
              className="lf-select"
              value={statusFilter}
              onChange={(e) => {
                setPage(0);
                setStatusFilter(e.target.value);
              }}
            >
              <option value="">All Statuses</option>
              {CAMPAIGN_STATUSES.map((status) => (
                <option key={status} value={status}>
                  {status}
                </option>
              ))}
            </select>
          </div>

          <div className="lf-field" style={{ minWidth: '150px' }}>
            <label htmlFor="campaign-product-filter" className="lf-label">Product</label>
            <select
              id="campaign-product-filter"
              className="lf-select"
              value={productFilter}
              onChange={(e) => {
                setPage(0);
                setProductFilter(e.target.value);
              }}
            >
              <option value="">All Products</option>
              {PRODUCTS.map((code) => (
                <option key={code} value={code}>
                  {code}
                </option>
              ))}
            </select>
          </div>

          <button type="submit" className="lf-btn lf-btn-secondary">
            Search
          </button>
        </form>

        {loadError && (
          <div style={{ marginBottom: '1rem' }}>
            <AlertBanner variant="error" message={loadError} />
          </div>
        )}

        {loading ? (
          <LoadingSpinner label="Loading campaigns..." />
        ) : (
          <>
            <DataTable
              columns={columns}
              rows={campaignsPage.items || []}
              emptyMessage="No campaigns found matching your filters."
            />
            <Pagination
              page={campaignsPage.page}
              totalPages={campaignsPage.totalPages}
              onPageChange={setPage}
            />
          </>
        )}
      </section>
    </div>
  );
}
