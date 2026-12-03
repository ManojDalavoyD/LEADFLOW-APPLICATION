import { describe, expect, it, vi } from 'vitest';
import { render, screen } from '@testing-library/react';
import AnalyticsPage from './AnalyticsPage';
import { fetchRoleAnalyticsApi } from '../../api/analyticsApi';

vi.mock('../../api/analyticsApi', () => ({ fetchRoleAnalyticsApi: vi.fn() }));

describe('AnalyticsPage', () => {
  it('renders scoped metrics and useful empty chart states', async () => {
    fetchRoleAnalyticsApi.mockResolvedValueOnce({
      scopeDescription: 'Your assigned leads and resulting outcomes.',
      filterOptions: { campaigns: [], agents: [], products: ['HEALTH'] },
      kpis: [{ key: 'lead_conversion_rate', label: 'Lead Conversion Rate', numerator: 0, denominator: 0,
        formula: 'Converted leads / Leads created', formattedValue: '0.00%' }],
      funnelStages: [],
      statusDistribution: [],
      timeline: [],
      productBreakdown: [],
      primaryTimelineLabel: 'Leads',
      secondaryTimelineLabel: 'Conversions',
    });

    render(<AnalyticsPage role="SALES_AGENT" />);

    expect(await screen.findByRole('heading', { name: 'Sales performance' })).toBeInTheDocument();
    expect(screen.getByText('Your assigned leads and resulting outcomes.')).toBeInTheDocument();
    expect(screen.getByText('Lead Conversion Rate')).toBeInTheDocument();
    expect(screen.getByText('No records match these filters.')).toBeInTheDocument();
    expect(screen.getByText('No status records in this date range.')).toBeInTheDocument();
    expect(screen.getByText('No activity in this date range.')).toBeInTheDocument();
    expect(fetchRoleAnalyticsApi).toHaveBeenCalledWith('SALES_AGENT', expect.objectContaining({
      campaignId: '', productCode: '', assignedAgentId: '',
    }));
  });
});
