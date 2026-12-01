import { zodResolver } from '@hookform/resolvers/zod';
import { useState } from 'react';
import { useForm } from 'react-hook-form';
import { z } from 'zod';
import { changePasswordApi } from '../../api/authApi';
import AlertBanner from '../../components/AlertBanner';
import StatusBadge from '../../components/StatusBadge';
import { useAuth } from '../../hooks/useAuth';
import { getErrorMessage } from '../../utils/errorFormatter';

const passwordSchema = z
  .object({
    currentPassword: z.string().min(1, 'Current password is required'),
    newPassword: z.string().min(8, 'New password must be at least 8 characters'),
    confirmPassword: z.string().min(1, 'Please confirm your new password'),
  })
  .refine((data) => data.newPassword === data.confirmPassword, {
    message: 'New passwords do not match',
    path: ['confirmPassword'],
  });

export default function ProfilePage() {
  const { user } = useAuth();
  const [statusMessage, setStatusMessage] = useState(null);

  const {
    register,
    handleSubmit,
    reset,
    formState: { errors, isSubmitting },
  } = useForm({
    resolver: zodResolver(passwordSchema),
    defaultValues: {
      currentPassword: '',
      newPassword: '',
      confirmPassword: '',
    },
  });

  const onSubmit = async (values) => {
    setStatusMessage(null);
    try {
      await changePasswordApi({
        currentPassword: values.currentPassword,
        newPassword: values.newPassword,
      });
      reset();
      setStatusMessage({ variant: 'success', text: 'Password updated successfully.' });
    } catch (err) {
      setStatusMessage({
        variant: 'error',
        text: getErrorMessage(err, 'Could not update password.'),
      });
    }
  };

  return (
    <div className="lf-grid" style={{ gap: '1.5rem', maxWidth: '680px' }}>
      <section className="lf-card">
        <h2 style={{ marginTop: 0, color: 'var(--brand-navy)' }}>My Account</h2>
        <div style={{ display: 'grid', gap: '0.5rem' }}>
          <div>
            <strong>Name:</strong> {user?.fullName}
          </div>
          <div>
            <strong>Email:</strong> {user?.email}
          </div>
          <div>
            <strong>Role:</strong> <StatusBadge variant="info">{user?.role}</StatusBadge>
          </div>
          <div>
            <strong>Status:</strong>{' '}
            <StatusBadge variant={user?.active ? 'success' : 'danger'}>
              {user?.active ? 'ACTIVE' : 'INACTIVE'}
            </StatusBadge>
          </div>
        </div>
      </section>

      <section className="lf-card">
        <h2 style={{ marginTop: 0, color: 'var(--brand-navy)' }}>Change Password</h2>

        {statusMessage && (
          <div style={{ marginBottom: '1rem' }}>
            <AlertBanner variant={statusMessage.variant} message={statusMessage.text} />
          </div>
        )}

        <form className="lf-form" onSubmit={handleSubmit(onSubmit)} noValidate>
          <div className="lf-field">
            <label htmlFor="currentPassword" className="lf-label">
              Current Password
            </label>
            <input
              id="currentPassword"
              type="password"
              className="lf-input"
              {...register('currentPassword')}
            />
            {errors.currentPassword && (
              <span className="lf-field-error">{errors.currentPassword.message}</span>
            )}
          </div>

          <div className="lf-field">
            <label htmlFor="newPassword" className="lf-label">
              New Password
            </label>
            <input
              id="newPassword"
              type="password"
              className="lf-input"
              {...register('newPassword')}
            />
            {errors.newPassword && (
              <span className="lf-field-error">{errors.newPassword.message}</span>
            )}
          </div>

          <div className="lf-field">
            <label htmlFor="confirmPassword" className="lf-label">
              Confirm New Password
            </label>
            <input
              id="confirmPassword"
              type="password"
              className="lf-input"
              {...register('confirmPassword')}
            />
            {errors.confirmPassword && (
              <span className="lf-field-error">{errors.confirmPassword.message}</span>
            )}
          </div>

          <div>
            <button type="submit" className="lf-btn lf-btn-primary" disabled={isSubmitting}>
              {isSubmitting ? 'Updating...' : 'Update Password'}
            </button>
          </div>
        </form>
      </section>
    </div>
  );
}
