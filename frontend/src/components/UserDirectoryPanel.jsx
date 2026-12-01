import { zodResolver } from '@hookform/resolvers/zod';
import { useCallback, useEffect, useState } from 'react';
import { useForm } from 'react-hook-form';
import { z } from 'zod';
import { createUserApi, fetchUsersApi } from '../api/usersApi';
import AlertBanner from '../components/AlertBanner';
import DataTable from '../components/DataTable';
import LoadingSpinner from '../components/LoadingSpinner';
import Pagination from '../components/Pagination';
import StatusBadge from '../components/StatusBadge';
import { getErrorMessage } from '../utils/errorFormatter';

function buildCreateUserSchema(allowedRoles) {
  return z.object({
    fullName: z.string().trim().min(1, 'Full name is required').max(150),
    email: z.string().trim().email('Valid email is required'),
    password: z.string().min(8, 'Password must be at least 8 characters').max(100),
    phone: z.string().trim().max(30).optional().or(z.literal('')),
    role: z.enum(allowedRoles),
  });
}

export default function UserDirectoryPanel({
  title,
  subtitle,
  allowedCreateRoles,
  roleFilterOptions,
  extraColumns = [],
  onAfterLoad,
  refreshSignal = 0,
}) {
  const [usersPage, setUsersPage] = useState({ items: [], page: 0, totalPages: 0, totalItems: 0 });
  const [roleFilter, setRoleFilter] = useState('');
  const [page, setPage] = useState(0);
  const [loading, setLoading] = useState(true);
  const [loadError, setLoadError] = useState('');
  const [feedback, setFeedback] = useState(null);

  const schema = buildCreateUserSchema(allowedCreateRoles);

  const {
    register,
    handleSubmit,
    reset,
    formState: { errors, isSubmitting },
  } = useForm({
    resolver: zodResolver(schema),
    defaultValues: {
      fullName: '',
      email: '',
      password: '',
      phone: '',
      role: allowedCreateRoles[0],
    },
  });

  const loadUsers = useCallback(async () => {
    setLoading(true);
    setLoadError('');
    try {
      const params = { page, size: 10 };
      if (roleFilter) {
        params.role = roleFilter;
      }
      const data = await fetchUsersApi(params);
      setUsersPage(data);
      if (onAfterLoad) {
        onAfterLoad(data);
      }
    } catch (err) {
      setLoadError(getErrorMessage(err, 'Unable to load users.'));
    } finally {
      setLoading(false);
    }
  }, [page, roleFilter, onAfterLoad]);

  useEffect(() => {
    loadUsers();
  }, [loadUsers, refreshSignal]);

  const onCreateSubmit = async (values) => {
    setFeedback(null);
    try {
      const created = await createUserApi({
        fullName: values.fullName,
        email: values.email,
        password: values.password,
        phone: values.phone || null,
        role: values.role,
      });
      reset({
        fullName: '',
        email: '',
        password: '',
        phone: '',
        role: allowedCreateRoles[0],
      });
      setFeedback({ variant: 'success', text: `Created account for ${created.email} (${created.role}).` });
      await loadUsers();
    } catch (err) {
      setFeedback({ variant: 'error', text: getErrorMessage(err, 'Failed to create employee.') });
    }
  };

  const baseColumns = [
    { key: 'fullName', header: 'Name' },
    { key: 'email', header: 'Email' },
    {
      key: 'role',
      header: 'Role',
      render: (row) => <StatusBadge variant="info">{row.role}</StatusBadge>,
    },
    {
      key: 'active',
      header: 'Status',
      render: (row) => (
        <StatusBadge variant={row.active ? 'success' : 'danger'}>
          {row.active ? 'ACTIVE' : 'INACTIVE'}
        </StatusBadge>
      ),
    },
    ...extraColumns,
  ];

  return (
    <div className="lf-grid" style={{ gap: '1.5rem' }}>
      <section className="lf-card">
        <h2 style={{ marginTop: 0, marginBottom: '0.3rem', color: 'var(--brand-navy)' }}>{title}</h2>
        <p style={{ marginTop: 0, color: 'var(--text-muted)' }}>{subtitle}</p>

        {feedback && (
          <div style={{ marginBottom: '1rem' }}>
            <AlertBanner variant={feedback.variant} message={feedback.text} />
          </div>
        )}

        <form className="lf-form" onSubmit={handleSubmit(onCreateSubmit)} noValidate>
          <div className="lf-grid lf-grid-3">
            <div className="lf-field">
              <label htmlFor="create-fullName" className="lf-label">Full Name</label>
              <input id="create-fullName" className="lf-input" {...register('fullName')} />
              {errors.fullName && <span className="lf-field-error">{errors.fullName.message}</span>}
            </div>

            <div className="lf-field">
              <label htmlFor="create-email" className="lf-label">Work Email</label>
              <input id="create-email" type="email" className="lf-input" {...register('email')} />
              {errors.email && <span className="lf-field-error">{errors.email.message}</span>}
            </div>

            <div className="lf-field">
              <label htmlFor="create-phone" className="lf-label">Phone (optional)</label>
              <input id="create-phone" className="lf-input" {...register('phone')} />
              {errors.phone && <span className="lf-field-error">{errors.phone.message}</span>}
            </div>

            <div className="lf-field">
              <label htmlFor="create-password" className="lf-label">Temporary Password</label>
              <input id="create-password" type="password" className="lf-input" {...register('password')} />
              {errors.password && <span className="lf-field-error">{errors.password.message}</span>}
            </div>

            <div className="lf-field">
              <label htmlFor="create-role" className="lf-label">Role</label>
              <select id="create-role" className="lf-input" {...register('role')}>
                {allowedCreateRoles.map((r) => (
                  <option key={r} value={r}>{r}</option>
                ))}
              </select>
              {errors.role && <span className="lf-field-error">{errors.role.message}</span>}
            </div>
          </div>

          <div>
            <button type="submit" className="lf-btn lf-btn-primary" disabled={isSubmitting}>
              {isSubmitting ? 'Creating...' : 'Create Employee'}
            </button>
          </div>
        </form>
      </section>

      <section className="lf-card">
        <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', flexWrap: 'wrap', gap: '0.75rem', marginBottom: '1rem' }}>
          <h3 style={{ margin: 0, color: 'var(--brand-navy)' }}>
            Employees ({usersPage.totalItems ?? 0})
          </h3>
          <div style={{ display: 'flex', alignItems: 'center', gap: '0.5rem' }}>
            <label htmlFor="filter-role" className="lf-label" style={{ margin: 0 }}>Role:</label>
            <select
              id="filter-role"
              className="lf-input"
              style={{ width: 'auto' }}
              value={roleFilter}
              onChange={(e) => {
                setRoleFilter(e.target.value);
                setPage(0);
              }}
            >
              <option value="">All Permitted Roles</option>
              {roleFilterOptions.map((r) => (
                <option key={r} value={r}>{r}</option>
              ))}
            </select>
          </div>
        </div>

        {loadError && (
          <div style={{ marginBottom: '1rem' }}>
            <AlertBanner variant="error" message={loadError} />
          </div>
        )}

        {loading ? (
          <LoadingSpinner label="Loading employees..." />
        ) : (
          <>
            <DataTable columns={baseColumns} rows={usersPage.items || []} emptyMessage="No employees match the current filter." />
            <Pagination page={usersPage.page || 0} totalPages={usersPage.totalPages || 0} onPageChange={setPage} />
          </>
        )}
      </section>
    </div>
  );
}
