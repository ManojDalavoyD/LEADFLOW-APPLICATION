import { zodResolver } from '@hookform/resolvers/zod';
import { useEffect } from 'react';
import { useForm } from 'react-hook-form';
import { z } from 'zod';
import { PRODUCTS } from '../types/constants';

const campaignSchema = z
  .object({
    name: z.string().trim().min(1, 'Campaign name is required').max(200, 'Campaign name must not exceed 200 characters'),
    productCode: z.enum(PRODUCTS, { required_error: 'Product is required' }),
    budget: z.coerce
      .number({ invalid_type_error: 'Budget must be a valid number' })
      .positive('Budget must be greater than zero'),
    startDate: z.string().min(1, 'Start date is required'),
    endDate: z.string().min(1, 'End date is required'),
    description: z.string().max(4000, 'Description is too long').optional().or(z.literal('')),
  })
  .refine((data) => !data.startDate || !data.endDate || data.endDate > data.startDate, {
    message: 'End date must be after start date',
    path: ['endDate'],
  });

export default function CampaignForm({
  products = [],
  initialCampaign = null,
  onSubmit,
  onCancel,
}) {
  const isEditMode = Boolean(initialCampaign);

  const {
    register,
    handleSubmit,
    reset,
    formState: { errors, isSubmitting },
  } = useForm({
    resolver: zodResolver(campaignSchema),
    defaultValues: {
      name: initialCampaign?.name || '',
      productCode: initialCampaign?.productCode || products[0]?.productCode || 'HEALTH',
      budget: initialCampaign?.budget ?? '',
      startDate: initialCampaign?.startDate || '',
      endDate: initialCampaign?.endDate || '',
      description: initialCampaign?.description || '',
    },
  });

  useEffect(() => {
    reset({
      name: initialCampaign?.name || '',
      productCode: initialCampaign?.productCode || products[0]?.productCode || 'HEALTH',
      budget: initialCampaign?.budget ?? '',
      startDate: initialCampaign?.startDate || '',
      endDate: initialCampaign?.endDate || '',
      description: initialCampaign?.description || '',
    });
  }, [initialCampaign, products, reset]);

  const productOptions = products.length
    ? products
    : PRODUCTS.map((code) => ({ productCode: code, productName: code }));

  return (
    <form className="lf-form" onSubmit={handleSubmit(onSubmit)} noValidate>
      <div className="lf-grid lf-grid-2">
        <div className="lf-field">
          <label htmlFor="campaign-name" className="lf-label">Campaign Name</label>
          <input id="campaign-name" className="lf-input" {...register('name')} />
          {errors.name && <span className="lf-field-error">{errors.name.message}</span>}
        </div>

        <div className="lf-field">
          <label htmlFor="campaign-product" className="lf-label">Insurance Product</label>
          <select id="campaign-product" className="lf-select" {...register('productCode')}>
            {productOptions.map((p) => (
              <option key={p.productCode} value={p.productCode}>
                {p.productName} ({p.productCode})
              </option>
            ))}
          </select>
          {errors.productCode && <span className="lf-field-error">{errors.productCode.message}</span>}
        </div>

        <div className="lf-field">
          <label htmlFor="campaign-budget" className="lf-label">Budget (INR)</label>
          <input
            id="campaign-budget"
            type="number"
            step="0.01"
            min="0.01"
            className="lf-input"
            {...register('budget')}
          />
          {errors.budget && <span className="lf-field-error">{errors.budget.message}</span>}
        </div>

        <div className="lf-grid lf-grid-2">
          <div className="lf-field">
            <label htmlFor="campaign-start-date" className="lf-label">Start Date</label>
            <input id="campaign-start-date" type="date" className="lf-input" {...register('startDate')} />
            {errors.startDate && <span className="lf-field-error">{errors.startDate.message}</span>}
          </div>

          <div className="lf-field">
            <label htmlFor="campaign-end-date" className="lf-label">End Date</label>
            <input id="campaign-end-date" type="date" className="lf-input" {...register('endDate')} />
            {errors.endDate && <span className="lf-field-error">{errors.endDate.message}</span>}
          </div>
        </div>
      </div>

      <div className="lf-field">
        <label htmlFor="campaign-description" className="lf-label">Description</label>
        <textarea
          id="campaign-description"
          rows={3}
          className="lf-input"
          placeholder="Target audience, offer summary, and campaign goals"
          {...register('description')}
        />
        {errors.description && <span className="lf-field-error">{errors.description.message}</span>}
      </div>

      <div style={{ display: 'flex', gap: '0.75rem', justifyContent: 'flex-end' }}>
        {onCancel && (
          <button type="button" className="lf-btn lf-btn-secondary" onClick={onCancel}>
            Cancel
          </button>
        )}
        <button type="submit" className="lf-btn lf-btn-primary" disabled={isSubmitting}>
          {isSubmitting ? 'Saving...' : isEditMode ? 'Save Changes' : 'Create Campaign'}
        </button>
      </div>
    </form>
  );
}
