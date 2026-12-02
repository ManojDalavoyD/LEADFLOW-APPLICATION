import { zodResolver } from '@hookform/resolvers/zod';
import { useEffect, useState } from 'react';
import { useForm } from 'react-hook-form';
import { z } from 'zod';
import { fetchBackendHealth } from '../../api/healthApi';
import { API_BASE_URL } from '../../api/httpClient';
import {
  fetchPublicActiveCampaignsApi,
  submitPublicCampaignInquiryApi,
} from '../../api/publicCampaignApi';
import AlertBanner from '../../components/AlertBanner';
import LoadingSpinner from '../../components/LoadingSpinner';
import StatusBadge from '../../components/StatusBadge';
import { PRODUCT_BADGE_VARIANTS } from '../../types/constants';
import { getErrorMessage } from '../../utils/errorFormatter';

const inquirySchema = z.object({
  fullName: z.string().trim().min(1, 'Full name is required').max(150),
  email: z.string().trim().email('Valid email is required'),
  phone: z
    .string()
    .trim()
    .regex(/^(\+91[\s-]?)?[6-9][0-9]{9}$/, 'Enter a valid 10-digit Indian mobile number'),
  age: z.coerce
    .number({ invalid_type_error: 'Age is required' })
    .int('Age must be a whole number')
    .min(18, 'Minimum age is 18')
    .max(100, 'Maximum age is 100'),
  coverageAmount: z.coerce
    .number({ invalid_type_error: 'Coverage amount is required' })
    .positive('Coverage amount must be greater than zero'),
  consentGiven: z.literal(true, {
    errorMap: () => ({ message: 'You must provide explicit consent before submitting' }),
  }),
});

export default function HomePage() {
  const [status, setStatus] = useState('loading');
  const [healthData, setHealthData] = useState(null);
  const [errorMessage, setErrorMessage] = useState('');

  const [campaigns, setCampaigns] = useState([]);
  const [campaignsLoading, setCampaignsLoading] = useState(true);
  const [campaignsError, setCampaignsError] = useState('');
  const [selectedCampaign, setSelectedCampaign] = useState(null);
  const [submitError, setSubmitError] = useState('');
  const [confirmationMessage, setConfirmationMessage] = useState('');

  const {
    register,
    handleSubmit,
    reset,
    formState: { errors, isSubmitting },
  } = useForm({
    resolver: zodResolver(inquirySchema),
    defaultValues: {
      fullName: '',
      email: '',
      phone: '',
      age: '',
      coverageAmount: '',
      consentGiven: false,
    },
  });

  const checkHealth = async () => {
    setStatus('loading');
    setErrorMessage('');
    try {
      const data = await fetchBackendHealth();
      setHealthData(data);
      setStatus(data?.status === 'UP' ? 'up' : 'degraded');
    } catch (err) {
      setHealthData(null);
      setStatus('error');
      setErrorMessage(getErrorMessage(err, 'Unable to reach backend health endpoint.'));
    }
  };

  const loadActiveCampaigns = async () => {
    setCampaignsLoading(true);
    setCampaignsError('');
    try {
      const data = await fetchPublicActiveCampaignsApi();
      setCampaigns(Array.isArray(data) ? data : []);
    } catch (err) {
      setCampaigns([]);
      setCampaignsError(getErrorMessage(err, 'Unable to load running campaigns.'));
    } finally {
      setCampaignsLoading(false);
    }
  };

  useEffect(() => {
    checkHealth();
    loadActiveCampaigns();
  }, []);

  const openInquiryModal = (campaign) => {
    setSelectedCampaign(campaign);
    setSubmitError('');
    setConfirmationMessage('');
    reset({
      fullName: '',
      email: '',
      phone: '',
      age: '',
      coverageAmount: '',
      consentGiven: false,
    });
  };

  const onSubmitInquiry = async (values) => {
    if (!selectedCampaign) {
      return;
    }
    setSubmitError('');
    try {
      const result = await submitPublicCampaignInquiryApi(selectedCampaign.campaignCode, {
        fullName: values.fullName.trim(),
        email: values.email.trim(),
        phone: values.phone.trim(),
        age: Number(values.age),
        coverageAmount: Number(values.coverageAmount),
        consentGiven: true,
      });
      setConfirmationMessage(
        result.message || 'Thank you! Your inquiry has been submitted.',
      );
    } catch (err) {
      setSubmitError(getErrorMessage(err, 'Unable to submit your inquiry. Please try again.'));
    }
  };

  return (
    <div className="lf-grid" style={{ gap: '1.5rem' }}>
      <section className="lf-card">
        <div
          style={{
            display: 'flex',
            justifyContent: 'space-between',
            alignItems: 'center',
            flexWrap: 'wrap',
            gap: '1rem',
          }}
        >
          <div>
            <h1 style={{ margin: '0 0 0.4rem', color: 'var(--brand-navy)' }}>
              LeadFlow Insurance Platform
            </h1>
            <p style={{ margin: 0, color: 'var(--text-muted)' }}>
              Explore active insurance campaigns, request a personalized quote, and connect with a
              dedicated LeadFlow advisor.
            </p>
          </div>
          <StatusBadge variant="info">LeadFlow is ready</StatusBadge>
        </div>
      </section>

      <section className="lf-card" aria-label="Running Insurance Campaigns">
        <div
          style={{
            display: 'flex',
            justifyContent: 'space-between',
            alignItems: 'center',
            flexWrap: 'wrap',
            gap: '0.75rem',
            marginBottom: '1rem',
          }}
        >
          <div>
            <h2 style={{ margin: 0, color: 'var(--brand-navy)', fontSize: '1.15rem' }}>
              Running Insurance Campaigns
            </h2>
            <p style={{ margin: '0.25rem 0 0', color: 'var(--text-muted)', fontSize: '0.9rem' }}>
              Select any active offer below to request a personalized quote.
            </p>
          </div>
          <button
            type="button"
            className="lf-btn lf-btn-secondary"
            onClick={loadActiveCampaigns}
            disabled={campaignsLoading}
          >
            Refresh Offers
          </button>
        </div>

        {campaignsLoading && <LoadingSpinner label="Loading active campaigns..." />}
        {!campaignsLoading && campaignsError && (
          <AlertBanner variant="error" message={campaignsError} />
        )}
        {!campaignsLoading && !campaignsError && campaigns.length === 0 && (
          <AlertBanner
            variant="info"
            message="No active campaigns are running right now. Check back soon or contact an advisor."
          />
        )}
        {!campaignsLoading && !campaignsError && campaigns.length > 0 && (
          <div className="lf-grid lf-grid-3">
            {campaigns.map((camp) => (
              <article
                key={camp.campaignCode}
                className="lf-card"
                style={{
                  backgroundColor: 'var(--bg-ivory)',
                  display: 'flex',
                  flexDirection: 'column',
                  justifyContent: 'space-between',
                  gap: '0.85rem',
                }}
              >
                <div>
                  <div
                    style={{
                      display: 'flex',
                      justifyContent: 'space-between',
                      alignItems: 'center',
                      gap: '0.5rem',
                      marginBottom: '0.5rem',
                    }}
                  >
                    <StatusBadge variant={PRODUCT_BADGE_VARIANTS[camp.productCode] || 'neutral'}>
                      {camp.productName || camp.productCode}
                    </StatusBadge>
                    <span style={{ fontSize: '0.78rem', color: 'var(--text-muted)' }}>
                      {camp.campaignCode}
                    </span>
                  </div>
                  <h3 style={{ margin: '0 0 0.4rem', color: 'var(--brand-navy)', fontSize: '1.05rem' }}>
                    {camp.name}
                  </h3>
                  <p style={{ margin: '0 0 0.5rem', color: 'var(--text-muted)', fontSize: '0.9rem' }}>
                    {camp.description || 'Personalized coverage options tailored to your needs.'}
                  </p>
                  <div style={{ fontSize: '0.8rem', color: 'var(--text-muted)' }}>
                    Valid: {camp.startDate} to {camp.endDate}
                  </div>
                </div>
                <button
                  type="button"
                  className="lf-btn lf-btn-primary"
                  onClick={() => openInquiryModal(camp)}
                >
                  Request Quote
                </button>
              </article>
            ))}
          </div>
        )}
      </section>

      <section className="lf-grid lf-grid-3">
        <article className="lf-card">
          <h2 style={{ marginTop: 0, color: 'var(--brand-navy)', fontSize: '1.05rem' }}>
            Health Insurance
          </h2>
          <p style={{ marginBottom: 0, color: 'var(--text-muted)' }}>
            Annual sum insured plans with transparent campaign and quote tracking.
          </p>
        </article>
        <article className="lf-card">
          <h2 style={{ marginTop: 0, color: 'var(--brand-navy)', fontSize: '1.05rem' }}>
            Motor Insurance
          </h2>
          <p style={{ marginBottom: 0, color: 'var(--text-muted)' }}>
            Insured Declared Value (IDV) coverage options and rapid agent follow-ups.
          </p>
        </article>
        <article className="lf-card">
          <h2 style={{ marginTop: 0, color: 'var(--brand-navy)', fontSize: '1.05rem' }}>
            Life Insurance
          </h2>
          <p style={{ marginBottom: 0, color: 'var(--text-muted)' }}>
            Sum assured protection reviewed through structured underwriting rules.
          </p>
        </article>
      </section>

      <section className="lf-card">
        <div
          style={{
            display: 'flex',
            justifyContent: 'space-between',
            alignItems: 'center',
            flexWrap: 'wrap',
            gap: '0.75rem',
            marginBottom: '0.75rem',
          }}
        >
          <h2 style={{ margin: 0, fontSize: '1.05rem', color: 'var(--brand-navy)' }}>
            Backend Connectivity Check
          </h2>
          <button
            type="button"
            className="lf-btn lf-btn-primary"
            onClick={checkHealth}
            disabled={status === 'loading'}
          >
            Refresh Health
          </button>
        </div>
        <p style={{ marginTop: 0, fontSize: '0.88rem', color: 'var(--text-muted)' }}>
          Backend health: <code>{API_BASE_URL || 'same origin'}/actuator/health</code>
        </p>

        {status === 'loading' && <LoadingSpinner label="Checking backend health..." />}
        {status === 'up' && (
          <AlertBanner variant="success" message={`Backend status: ${healthData?.status || 'UP'}`} />
        )}
        {status === 'degraded' && (
          <AlertBanner
            variant="warning"
            message={`Backend status: ${healthData?.status || 'DEGRADED'}`}
          />
        )}
        {status === 'error' && <AlertBanner variant="error" message={errorMessage} />}
      </section>

      {selectedCampaign && (
        <div
          role="dialog"
          aria-modal="true"
          aria-label={`Request Quote — ${selectedCampaign.name}`}
          onClick={(e) => {
            if (e.target === e.currentTarget && !isSubmitting) {
              setSelectedCampaign(null);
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
              maxWidth: '640px',
              maxHeight: '90vh',
              overflowY: 'auto',
              boxShadow: '0 20px 50px rgba(15, 23, 42, 0.28)',
            }}
          >
            <div
              style={{
                display: 'flex',
                justifyContent: 'space-between',
                alignItems: 'center',
                gap: '0.75rem',
                marginBottom: '1rem',
              }}
            >
              <div>
                <h2 style={{ margin: 0, color: 'var(--brand-navy)', fontSize: '1.15rem' }}>
                  {selectedCampaign.name}
                </h2>
                <div style={{ fontSize: '0.85rem', color: 'var(--text-muted)' }}>
                  {selectedCampaign.productName} ({selectedCampaign.campaignCode})
                </div>
              </div>
              <button
                type="button"
                className="lf-btn lf-btn-secondary"
                onClick={() => setSelectedCampaign(null)}
              >
                Close
              </button>
            </div>

            {confirmationMessage ? (
              <div style={{ display: 'grid', gap: '1rem' }}>
                <AlertBanner variant="success" message={confirmationMessage} />
                <div style={{ display: 'flex', justifyContent: 'flex-end' }}>
                  <button
                    type="button"
                    className="lf-btn lf-btn-primary"
                    onClick={() => setSelectedCampaign(null)}
                  >
                    Done
                  </button>
                </div>
              </div>
            ) : (
              <form className="lf-form" onSubmit={handleSubmit(onSubmitInquiry)} noValidate>
                {submitError && <AlertBanner variant="error" message={submitError} />}

                <div className="lf-grid lf-grid-2">
                  <div className="lf-field">
                    <label htmlFor="home-fullName" className="lf-label">
                      Full Name
                    </label>
                    <input id="home-fullName" className="lf-input" {...register('fullName')} />
                    {errors.fullName && (
                      <span className="lf-field-error">{errors.fullName.message}</span>
                    )}
                  </div>

                  <div className="lf-field">
                    <label htmlFor="home-email" className="lf-label">
                      Email Address
                    </label>
                    <input id="home-email" type="email" className="lf-input" {...register('email')} />
                    {errors.email && <span className="lf-field-error">{errors.email.message}</span>}
                  </div>

                  <div className="lf-field">
                    <label htmlFor="home-phone" className="lf-label">
                      Mobile Number
                    </label>
                    <input
                      id="home-phone"
                      className="lf-input"
                      placeholder="+91 9876543210"
                      {...register('phone')}
                    />
                    {errors.phone && <span className="lf-field-error">{errors.phone.message}</span>}
                  </div>

                  <div className="lf-grid lf-grid-2">
                    <div className="lf-field">
                      <label htmlFor="home-age" className="lf-label">
                        Age
                      </label>
                      <input id="home-age" type="number" className="lf-input" {...register('age')} />
                      {errors.age && <span className="lf-field-error">{errors.age.message}</span>}
                    </div>

                    <div className="lf-field">
                      <label htmlFor="home-coverage" className="lf-label">
                        Desired Coverage (INR)
                      </label>
                      <input
                        id="home-coverage"
                        type="number"
                        className="lf-input"
                        {...register('coverageAmount')}
                      />
                      {errors.coverageAmount && (
                        <span className="lf-field-error">{errors.coverageAmount.message}</span>
                      )}
                    </div>
                  </div>
                </div>

                <div className="lf-field">
                  <label
                    style={{
                      display: 'flex',
                      alignItems: 'flex-start',
                      gap: '0.5rem',
                      cursor: 'pointer',
                    }}
                  >
                    <input type="checkbox" {...register('consentGiven')} />
                    <span>
                      I consent to LeadFlow Insurance contacting me regarding this offer and
                      processing my submitted details.
                    </span>
                  </label>
                  {errors.consentGiven && (
                    <span className="lf-field-error">{errors.consentGiven.message}</span>
                  )}
                </div>

                <div style={{ display: 'flex', justifyContent: 'flex-end', gap: '0.75rem' }}>
                  <button
                    type="button"
                    className="lf-btn lf-btn-secondary"
                    onClick={() => setSelectedCampaign(null)}
                  >
                    Cancel
                  </button>
                  <button type="submit" className="lf-btn lf-btn-primary" disabled={isSubmitting}>
                    {isSubmitting ? 'Submitting...' : 'Submit Inquiry'}
                  </button>
                </div>
              </form>
            )}
          </div>
        </div>
      )}
    </div>
  );
}
