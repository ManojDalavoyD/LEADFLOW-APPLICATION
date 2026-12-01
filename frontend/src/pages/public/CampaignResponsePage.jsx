import { zodResolver } from '@hookform/resolvers/zod';
import { useEffect, useState } from 'react';
import { useForm } from 'react-hook-form';
import { Link, useParams, useSearchParams } from 'react-router-dom';
import { z } from 'zod';
import { resolveCampaignLinkApi, submitCampaignResponseApi } from '../../api/publicCampaignApi';
import AlertBanner from '../../components/AlertBanner';
import LoadingSpinner from '../../components/LoadingSpinner';
import StatusBadge from '../../components/StatusBadge';
import { getErrorMessage } from '../../utils/errorFormatter';

const responseSchema = z.object({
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

export default function CampaignResponsePage() {
  const { campaignCode } = useParams();
  const [searchParams] = useSearchParams();
  const token = searchParams.get('key') || '';

  const [state, setState] = useState(token ? 'loading' : 'error'); // 'loading' | 'ready' | 'submitted' | 'error'
  const [campaignInfo, setCampaignInfo] = useState(null);
  const [errorMessage, setErrorMessage] = useState(
    token ? '' : 'This campaign link is missing a valid access key.'
  );
  const [submitError, setSubmitError] = useState('');
  const [confirmationMessage, setConfirmationMessage] = useState('');

  const {
    register,
    handleSubmit,
    reset,
    formState: { errors, isSubmitting },
  } = useForm({
    resolver: zodResolver(responseSchema),
    defaultValues: {
      fullName: '',
      email: '',
      phone: '',
      age: '',
      coverageAmount: '',
      consentGiven: false,
    },
  });

  useEffect(() => {
    if (!token) {
      setState('error');
      setErrorMessage('This campaign link is missing a valid access key.');
      return;
    }

    let cancelled = false;
    async function load() {
      setState('loading');
      setErrorMessage('');
      try {
        const data = await resolveCampaignLinkApi(token);
        if (cancelled) {
          return;
        }
        if (data?.alreadyResponded) {
          setState('submitted');
          setConfirmationMessage(
            data.message || 'Thank you! Your response for this campaign has already been recorded.'
          );
          return;
        }
        setCampaignInfo(data);
        reset({
          fullName: data?.prefillName || '',
          email: data?.prefillEmail || '',
          phone: '',
          age: '',
          coverageAmount: '',
          consentGiven: false,
        });
        setState('ready');
      } catch (err) {
        if (!cancelled) {
          setState('error');
          setErrorMessage(
            getErrorMessage(err, 'This campaign link is invalid, expired, or no longer active.')
          );
        }
      }
    }

    load();
    return () => {
      cancelled = true;
    };
  }, [token, reset]);

  const onSubmit = async (values) => {
    setSubmitError('');
    try {
      const result = await submitCampaignResponseApi({
        token,
        fullName: values.fullName,
        email: values.email,
        phone: values.phone,
        age: Number(values.age),
        coverageAmount: Number(values.coverageAmount),
        consentGiven: Boolean(values.consentGiven),
      });
      setConfirmationMessage(
        result?.message || 'Thank you! Your insurance inquiry has been received and a specialist will contact you soon.'
      );
      setState('submitted');
    } catch (err) {
      setSubmitError(getErrorMessage(err, 'Unable to submit your response. Please check your details.'));
    }
  };

  if (state === 'loading') {
    return (
      <section className="lf-card">
        <LoadingSpinner label="Validating your campaign invitation..." />
      </section>
    );
  }

  if (state === 'error') {
    return (
      <section className="lf-card" aria-label="Invalid Campaign Link">
        <h1 style={{ marginTop: 0, color: 'var(--brand-navy)' }}>Link Unavailable</h1>
        <div style={{ marginBottom: '1rem' }}>
          <AlertBanner variant="error" message={errorMessage} />
        </div>
        <Link to="/" className="lf-btn lf-btn-secondary">
          Return to Home
        </Link>
      </section>
    );
  }

  if (state === 'submitted') {
    return (
      <section className="lf-card" aria-label="Response Confirmation">
        <h1 style={{ marginTop: 0, color: 'var(--brand-navy)' }}>Thank You!</h1>
        <div style={{ marginBottom: '1rem' }}>
          <AlertBanner variant="success" message={confirmationMessage} />
        </div>
        <p style={{ color: 'var(--text-muted)' }}>
          Campaign Reference: <strong>{campaignInfo?.campaignCode || campaignCode}</strong>
        </p>
        <Link to="/" className="lf-btn lf-btn-secondary">
          Return to Home
        </Link>
      </section>
    );
  }

  return (
    <div className="lf-grid" style={{ gap: '1.5rem' }}>
      <section className="lf-card">
        <div style={{ display: 'flex', alignItems: 'center', gap: '0.6rem', flexWrap: 'wrap' }}>
          <h1 style={{ margin: 0, color: 'var(--brand-navy)' }}>
            {campaignInfo?.campaignName || 'Insurance Offer'}
          </h1>
          {campaignInfo?.productCode && (
            <StatusBadge variant="info">{campaignInfo.productName || campaignInfo.productCode}</StatusBadge>
          )}
        </div>
        {campaignInfo?.description && (
          <p style={{ margin: '0.6rem 0 0', color: 'var(--text-muted)' }}>{campaignInfo.description}</p>
        )}
      </section>

      <section className="lf-card">
        <h2 style={{ marginTop: 0, color: 'var(--brand-navy)' }}>Request Your Personalized Quote</h2>
        {submitError && (
          <div style={{ marginBottom: '1rem' }}>
            <AlertBanner variant="error" message={submitError} />
          </div>
        )}

        <form className="lf-form" onSubmit={handleSubmit(onSubmit)} noValidate>
          <div className="lf-grid lf-grid-2">
            <div className="lf-field">
              <label htmlFor="resp-fullName" className="lf-label">Full Name</label>
              <input id="resp-fullName" className="lf-input" {...register('fullName')} />
              {errors.fullName && <span className="lf-field-error">{errors.fullName.message}</span>}
            </div>

            <div className="lf-field">
              <label htmlFor="resp-email" className="lf-label">Email Address</label>
              <input id="resp-email" type="email" className="lf-input" {...register('email')} />
              {errors.email && <span className="lf-field-error">{errors.email.message}</span>}
            </div>

            <div className="lf-field">
              <label htmlFor="resp-phone" className="lf-label">Mobile Number</label>
              <input id="resp-phone" className="lf-input" placeholder="+91 9876543210" {...register('phone')} />
              {errors.phone && <span className="lf-field-error">{errors.phone.message}</span>}
            </div>

            <div className="lf-grid lf-grid-2">
              <div className="lf-field">
                <label htmlFor="resp-age" className="lf-label">Age</label>
                <input id="resp-age" type="number" className="lf-input" {...register('age')} />
                {errors.age && <span className="lf-field-error">{errors.age.message}</span>}
              </div>

              <div className="lf-field">
                <label htmlFor="resp-coverage" className="lf-label">Desired Coverage (INR)</label>
                <input id="resp-coverage" type="number" className="lf-input" {...register('coverageAmount')} />
                {errors.coverageAmount && (
                  <span className="lf-field-error">{errors.coverageAmount.message}</span>
                )}
              </div>
            </div>
          </div>

          <div className="lf-field">
            <label style={{ display: 'flex', alignItems: 'flex-start', gap: '0.5rem', cursor: 'pointer' }}>
              <input type="checkbox" {...register('consentGiven')} />
              <span>
                I consent to LeadFlow Insurance contacting me regarding this insurance offer and processing my
                submitted details.
              </span>
            </label>
            {errors.consentGiven && <span className="lf-field-error">{errors.consentGiven.message}</span>}
          </div>

          <div style={{ display: 'flex', justifyContent: 'flex-end' }}>
            <button type="submit" className="lf-btn lf-btn-primary" disabled={isSubmitting}>
              {isSubmitting ? 'Submitting...' : 'Submit Response'}
            </button>
          </div>
        </form>
      </section>
    </div>
  );
}
