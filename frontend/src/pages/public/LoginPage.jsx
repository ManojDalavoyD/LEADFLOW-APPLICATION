import { zodResolver } from '@hookform/resolvers/zod';
import { useState } from 'react';
import { useForm } from 'react-hook-form';
import { Navigate, useNavigate } from 'react-router-dom';
import { z } from 'zod';
import AlertBanner from '../../components/AlertBanner';
import { useAuth } from '../../hooks/useAuth';
import { getErrorMessage } from '../../utils/errorFormatter';
import { getHomeRouteForRole } from '../../utils/roleNavigation';

const loginSchema = z.object({
  email: z.string().trim().email('Please enter a valid work email'),
  password: z.string().min(1, 'Password is required'),
});

export default function LoginPage() {
  const { isAuthenticated, user, login } = useAuth();
  const navigate = useNavigate();
  const [serverError, setServerError] = useState('');

  const {
    register,
    handleSubmit,
    formState: { errors, isSubmitting },
  } = useForm({
    resolver: zodResolver(loginSchema),
    defaultValues: {
      email: '',
      password: '',
    },
  });

  if (isAuthenticated && user) {
    return <Navigate to={getHomeRouteForRole(user.role)} replace />;
  }

  const onSubmit = async (values) => {
    setServerError('');
    try {
      const data = await login(values);
      navigate(getHomeRouteForRole(data.user.role), { replace: true });
    } catch (err) {
      setServerError(getErrorMessage(err, 'Unable to sign in. Please verify your credentials.'));
    }
  };

  return (
    <div className="lf-card" style={{ maxWidth: '460px', margin: '2rem auto' }}>
      <h1 style={{ marginTop: 0, marginBottom: '0.35rem', color: 'var(--brand-navy)' }}>
        Employee Sign In
      </h1>
      <p style={{ marginTop: 0, marginBottom: '1.25rem', color: 'var(--text-muted)' }}>
        Sign in with your LeadFlow staff account to open your role workspace.
      </p>

      {serverError && (
        <div style={{ marginBottom: '1rem' }}>
          <AlertBanner variant="error" message={serverError} />
        </div>
      )}

      <form className="lf-form" onSubmit={handleSubmit(onSubmit)} noValidate>
        <div className="lf-field">
          <label htmlFor="email" className="lf-label">
            Work Email
          </label>
          <input
            id="email"
            type="email"
            autoComplete="email"
            className="lf-input"
            placeholder="name@leadflow.local"
            {...register('email')}
          />
          {errors.email && <span className="lf-field-error">{errors.email.message}</span>}
        </div>

        <div className="lf-field">
          <label htmlFor="password" className="lf-label">
            Password
          </label>
          <input
            id="password"
            type="password"
            autoComplete="current-password"
            className="lf-input"
            placeholder="Enter password"
            {...register('password')}
          />
          {errors.password && <span className="lf-field-error">{errors.password.message}</span>}
        </div>

        <button type="submit" className="lf-btn lf-btn-primary" disabled={isSubmitting}>
          {isSubmitting ? 'Signing in...' : 'Sign In'}
        </button>
      </form>
    </div>
  );
}
