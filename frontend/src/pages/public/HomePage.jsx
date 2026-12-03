import { zodResolver } from '@hookform/resolvers/zod';
import { useEffect, useState } from 'react';
import { useForm } from 'react-hook-form';
import { z } from 'zod';
import {
  fetchPublicActiveCampaignsApi,
  submitPublicCampaignInquiryApi,
} from '../../api/publicCampaignApi';
import AlertBanner from '../../components/AlertBanner';
import LoadingSpinner from '../../components/LoadingSpinner';
import StatusBadge from '../../components/StatusBadge';
import { PRODUCT_BADGE_VARIANTS } from '../../types/constants';
import { getErrorMessage } from '../../utils/errorFormatter';
import './HomePage.css';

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
    <div className="lf-home-page">
      <section className="lf-home-hero">
        <div className="lf-home-hero-copy">
          <span className="lf-home-eyebrow">Insurance made more personal</span>
          <h1>Find cover that fits the life you’re building.</h1>
          <p>Explore current LeadFlow offers, compare the details, and ask an advisor to help you choose the right next step.</p>
          <a className="lf-btn lf-btn-primary" href="#campaigns">Explore active offers <span aria-hidden="true">↓</span></a>
          <div className="lf-home-hero-points"><span>✓ Clear offer details</span><span>✓ Advisor follow-up</span><span>✓ No obligation inquiry</span></div>
        </div>
        <div className="lf-home-hero-art" aria-hidden="true">
          <div className="lf-home-orbit lf-home-orbit-one" /><div className="lf-home-orbit lf-home-orbit-two" />
          <div className="lf-home-shield">＋</div>
          <div className="lf-home-art-label"><strong>Protection,</strong><span>with a clearer path forward.</span></div>
        </div>
      </section>

      <section className="lf-home-campaign-section" id="campaigns" aria-label="Running Insurance Campaigns">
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
            <span className="lf-home-eyebrow">Explore current offers</span>
            <h2 className="lf-home-section-title">Campaigns tailored for what matters</h2>
            <p className="lf-home-section-copy">
              Browse available insurance campaigns and request a personal follow-up when one feels right.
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
              className="lf-home-campaign-card"
              >
                <div>
                  <div
                    className="lf-home-campaign-meta"
                  >
                    <StatusBadge variant={PRODUCT_BADGE_VARIANTS[camp.productCode] || 'neutral'}>
                      {camp.productName || camp.productCode}
                    </StatusBadge>
                    <span style={{ fontSize: '0.78rem', color: 'var(--text-muted)' }}>
                      {camp.campaignCode}
                    </span>
                  </div>
                  <h3 className="lf-home-campaign-title">
                    {camp.name}
                  </h3>
                  <p className="lf-home-campaign-description">
                    {camp.description || 'Personalized coverage options tailored to your needs.'}
                  </p>
                  <div className="lf-home-campaign-dates">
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

      <section className="lf-home-how">
        <div className="lf-home-how-heading"><span className="lf-home-eyebrow">A simpler way to start</span><h2 className="lf-home-section-title">From offer to conversation in three steps</h2></div>
        <article className="lf-card">
          <span className="lf-home-step">01</span><h3>Explore</h3><p>Review active offers across health, motor, and life cover.</p>
        </article>
        <article className="lf-card">
          <span className="lf-home-step">02</span><h3>Share what you need</h3><p>Send a short inquiry for the campaign you’re considering.</p>
        </article>
        <article className="lf-card">
          <span className="lf-home-step">03</span><h3>Talk it through</h3><p>A LeadFlow advisor can help explain options and next steps.</p>
        </article>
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
