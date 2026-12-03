import { useCallback, useEffect, useMemo, useState } from 'react';
import { fetchRoleAnalyticsApi } from '../../api/analyticsApi';
import AlertBanner from '../../components/AlertBanner';
import LoadingSpinner from '../../components/LoadingSpinner';
import { PRODUCTS } from '../../types/constants';
import { getErrorMessage } from '../../utils/errorFormatter';
import './AnalyticsPage.css';

const ROLE_TITLES = {
  ADMIN: 'Platform analytics',
  MARKETING_MANAGER: 'Marketing analytics',
  CAMPAIGN_MANAGER: 'Campaign analytics',
  SALES_AGENT: 'Sales performance',
  UNDERWRITER: 'Underwriting analytics',
};

function localDateString(date) {
  const year = date.getFullYear();
  const month = String(date.getMonth() + 1).padStart(2, '0');
  const day = String(date.getDate()).padStart(2, '0');
  return `${year}-${month}-${day}`;
}

function defaultDateRange() {
  const today = new Date();
  const from = new Date(today);
  from.setDate(today.getDate() - 29);
  return { fromDate: localDateString(from), toDate: localDateString(today) };
}

function MetricCard({ metric }) {
  const value = metric.denominator === 0 && metric.numerator === 0 && metric.formula.includes('/')
    ? '—'
    : metric.formattedValue;

  return (
    <article className="lf-analytics-kpi lf-card">
      <p className="lf-analytics-kpi-label">{metric.label}</p>
      <strong className="lf-analytics-kpi-value">{value}</strong>
      <p className="lf-analytics-kpi-formula">
        {metric.denominator > 0 ? `${metric.numerator.toLocaleString()} / ${metric.denominator.toLocaleString()} · ` : ''}
        {metric.formula}
      </p>
    </article>
  );
}

function HorizontalBars({ points, emptyMessage = 'No records match these filters.' }) {
  const maxValue = Math.max(0, ...points.map((point) => point.value));
  if (maxValue === 0) return <p className="lf-analytics-empty">{emptyMessage}</p>;

  return (
    <div className="lf-analytics-bars">
      {points.map((point) => (
        <div className="lf-analytics-bar-row" key={point.label}>
          <div className="lf-analytics-bar-heading">
            <span title={point.hint}>{point.label}</span>
            <strong>{point.value.toLocaleString()}</strong>
          </div>
          <div
            className="lf-analytics-bar-track"
            role="img"
            aria-label={`${point.label}: ${point.value}. ${point.hint}`}
          >
            <span style={{ width: `${Math.max(2, (point.value / maxValue) * 100)}%` }} />
          </div>
          {point.hint && <small>{point.hint}</small>}
        </div>
      ))}
    </div>
  );
}

function StatusDonut({ points }) {
  const rows = points.filter((point) => point.value > 0);
  const total = rows.reduce((sum, point) => sum + point.value, 0);
  const colors = ['#244a73', '#2b8068', '#d49a32', '#8b6bb3', '#d56c55', '#6b879d'];
  if (!total) return <p className="lf-analytics-empty">No status records in this date range.</p>;

  let offset = 0;
  const circumference = 2 * Math.PI * 42;
  return (
    <div className="lf-analytics-donut-layout">
      <div className="lf-analytics-donut-wrap">
        <svg viewBox="0 0 100 100" role="img" aria-label={`Status distribution across ${total} records`}>
          <circle cx="50" cy="50" r="42" className="lf-analytics-donut-track" />
          {rows.map((point, index) => {
            const fraction = point.value / total;
            const segmentOffset = offset;
            offset += fraction * circumference;
            return (
              <circle
                key={point.label}
                cx="50" cy="50" r="42"
                className="lf-analytics-donut-segment"
                stroke={colors[index % colors.length]}
                strokeDasharray={`${fraction * circumference} ${circumference}`}
                strokeDashoffset={-segmentOffset}
              >
                <title>{`${point.label}: ${point.value} (${Math.round(fraction * 100)}%)`}</title>
              </circle>
            );
          })}
        </svg>
        <div className="lf-analytics-donut-total"><strong>{total.toLocaleString()}</strong><span>records</span></div>
      </div>
      <ul className="lf-analytics-donut-legend">
        {rows.map((point, index) => (
          <li key={point.label}>
            <i style={{ backgroundColor: colors[index % colors.length] }} />
            <span>{point.label}</span><strong>{point.value.toLocaleString()}</strong>
            <small>{Math.round((point.value / total) * 100)}%</small>
          </li>
        ))}
      </ul>
    </div>
  );
}

function TimelineChart({ points, primaryLabel, secondaryLabel }) {
  if (!points.length) return <p className="lf-analytics-empty">No activity in this date range.</p>;

  const width = 720;
  const height = 240;
  const left = 38;
  const right = 18;
  const top = 18;
  const bottom = 40;
  const values = points.flatMap((point) => [point.primaryCount, point.secondaryCount]);
  const max = Math.max(1, ...values);
  const xAt = (index) => (points.length === 1
    ? width / 2
    : left + (index * (width - left - right)) / (points.length - 1));
  const yAt = (value) => height - bottom - (value / max) * (height - top - bottom);
  const makePath = (key) => points.map((point, index) =>
    `${index === 0 ? 'M' : 'L'} ${xAt(index)} ${yAt(point[key])}`,
  ).join(' ');
  const labelIndexes = [...new Set([0, Math.floor((points.length - 1) / 2), points.length - 1])];

  return (
    <div className="lf-analytics-timeline-wrap">
      <div className="lf-analytics-legend">
        <span><i className="lf-analytics-legend-primary" />{primaryLabel}</span>
        <span><i className="lf-analytics-legend-secondary" />{secondaryLabel}</span>
      </div>
      <svg
        className="lf-analytics-timeline"
        viewBox={`0 0 ${width} ${height}`}
        role="img"
        aria-label={`${primaryLabel} and ${secondaryLabel} by date`}
      >
        {[0, 0.5, 1].map((fraction) => {
          const y = top + fraction * (height - top - bottom);
          return <line key={fraction} x1={left} x2={width - right} y1={y} y2={y} className="lf-analytics-gridline" />;
        })}
        <path d={makePath('primaryCount')} className="lf-analytics-line-primary" />
        <path d={makePath('secondaryCount')} className="lf-analytics-line-secondary" />
        {points.map((point, index) => (
          <g key={point.date}>
            <circle cx={xAt(index)} cy={yAt(point.primaryCount)} r="3.5" className="lf-analytics-dot-primary">
              <title>{`${point.date}: ${primaryLabel} ${point.primaryCount}`}</title>
            </circle>
            <circle cx={xAt(index)} cy={yAt(point.secondaryCount)} r="3.5" className="lf-analytics-dot-secondary">
              <title>{`${point.date}: ${secondaryLabel} ${point.secondaryCount}`}</title>
            </circle>
          </g>
        ))}
        {labelIndexes.map((index) => (
          <text key={points[index].date} x={xAt(index)} y={height - 12} textAnchor="middle" className="lf-analytics-axis-label">
            {points[index].date.slice(5)}
          </text>
        ))}
      </svg>
    </div>
  );
}

function ProductBreakdown({ rows, outcomeLabel }) {
  const total = rows.reduce((sum, row) => sum + row.total, 0);
  if (!total) return <p className="lf-analytics-empty">No product activity in this date range.</p>;

  return (
    <div className="lf-analytics-product-list">
      {rows.map((row) => (
        <div className="lf-analytics-product" key={row.label}>
          <div className="lf-analytics-product-heading">
            <span>{row.label}</span>
            <span>{row.outcomeCount.toLocaleString()} / {row.total.toLocaleString()} {outcomeLabel}</span>
          </div>
          <div className="lf-analytics-bar-track" role="img" aria-label={`${row.label}: ${row.ratePercent}% conversion`}>
            <span style={{ width: `${Math.max(0, Math.min(100, row.ratePercent))}%` }} />
          </div>
          <small>{row.ratePercent.toFixed(2)}% conversion rate</small>
        </div>
      ))}
    </div>
  );
}

export default function AnalyticsPage({ role }) {
  const [range, setRange] = useState(defaultDateRange);
  const [filters, setFilters] = useState({ campaignId: '', productCode: '', assignedAgentId: '' });
  const [applied, setApplied] = useState(() => ({ ...defaultDateRange(), campaignId: '', productCode: '', assignedAgentId: '' }));
  const [data, setData] = useState(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  const loadAnalytics = useCallback(async () => {
    setLoading(true);
    setError('');
    try {
      setData(await fetchRoleAnalyticsApi(role, applied));
    } catch (err) {
      setError(getErrorMessage(err, 'Unable to load analytics.'));
      setData(null);
    } finally {
      setLoading(false);
    }
  }, [role, applied]);

  useEffect(() => {
    loadAnalytics();
  }, [loadAnalytics]);

  const title = ROLE_TITLES[role] ?? 'Analytics';
  const campaignOptions = data?.filterOptions?.campaigns ?? [];
  const agentOptions = data?.filterOptions?.agents ?? [];
  const productOptions = useMemo(
    () => data?.filterOptions?.products?.length ? data.filterOptions.products : PRODUCTS,
    [data],
  );

  const setRangeValue = (event) => setRange((current) => ({ ...current, [event.target.name]: event.target.value }));
  const setFilterValue = (event) => setFilters((current) => ({ ...current, [event.target.name]: event.target.value }));
  const applyFilters = (event) => {
    event.preventDefault();
    setApplied({ ...range, ...filters });
  };
  const clearFilters = () => {
    const defaults = defaultDateRange();
    setRange(defaults);
    setFilters({ campaignId: '', productCode: '', assignedAgentId: '' });
    setApplied({ ...defaults, campaignId: '', productCode: '', assignedAgentId: '' });
  };

  return (
    <section className="lf-analytics-page" aria-labelledby="analytics-title">
      <div className="lf-analytics-page-heading">
        <div>
          <p className="lf-analytics-eyebrow">LeadFlow performance</p>
          <h2 id="analytics-title">{title}</h2>
          <p>{data?.scopeDescription ?? 'Live metrics calculated from your authorized application data.'}</p>
        </div>
        <button className="lf-btn lf-btn-secondary" type="button" onClick={loadAnalytics} disabled={loading}>
          Refresh data
        </button>
      </div>

      <form className="lf-analytics-filters lf-card" onSubmit={applyFilters}>
        <label>
          From
          <input name="fromDate" type="date" value={range.fromDate} onChange={setRangeValue} />
        </label>
        <label>
          To
          <input name="toDate" type="date" value={range.toDate} onChange={setRangeValue} />
        </label>
        <label>
          Campaign
          <select name="campaignId" value={filters.campaignId} onChange={setFilterValue}>
            <option value="">All campaigns in my access</option>
            {campaignOptions.map((option) => <option key={option.id} value={option.id}>{option.label}</option>)}
          </select>
        </label>
        <label>
          Product
          <select name="productCode" value={filters.productCode} onChange={setFilterValue}>
            <option value="">All products</option>
            {productOptions.map((product) => <option key={product} value={product}>{product}</option>)}
          </select>
        </label>
        {agentOptions.length > 0 && (
          <label>
            Sales agent
            <select name="assignedAgentId" value={filters.assignedAgentId} onChange={setFilterValue}>
              <option value="">All agents</option>
              {agentOptions.map((option) => <option key={option.id} value={option.id}>{option.label}</option>)}
            </select>
          </label>
        )}
        <div className="lf-analytics-filter-actions">
          <button className="lf-btn lf-btn-primary" type="submit" disabled={loading}>Apply filters</button>
          <button className="lf-btn lf-btn-secondary" type="button" onClick={clearFilters} disabled={loading}>Reset</button>
        </div>
      </form>

      {error && <AlertBanner variant="error" message={error} />}
      {loading && <div className="lf-analytics-loading"><LoadingSpinner label="Loading role-scoped analytics…" /></div>}

      {!loading && data && (
        <>
          <div className="lf-analytics-kpis">
            {data.kpis.map((metric) => <MetricCard key={metric.key} metric={metric} />)}
          </div>

          <div className="lf-analytics-grid">
            <section className="lf-card lf-analytics-panel">
              <div className="lf-analytics-panel-heading">
                <div><h3>Performance funnel</h3><p>Counts use the selected period and filters.</p></div>
              </div>
              <HorizontalBars points={data.funnelStages} />
            </section>
            <section className="lf-card lf-analytics-panel">
              <div className="lf-analytics-panel-heading">
                <div><h3>Status distribution</h3><p>Current status of records in the selected cohort.</p></div>
              </div>
              <StatusDonut points={data.statusDistribution} />
            </section>
            <section className="lf-card lf-analytics-panel lf-analytics-panel-wide">
              <div className="lf-analytics-panel-heading">
                <div><h3>Activity over time</h3><p>Daily event counts within the selected date range.</p></div>
              </div>
              <TimelineChart
                points={data.timeline}
                primaryLabel={data.primaryTimelineLabel}
                secondaryLabel={data.secondaryTimelineLabel}
              />
            </section>
            <section className="lf-card lf-analytics-panel">
              <div className="lf-analytics-panel-heading">
                <div>
                  <h3>{role === 'UNDERWRITER' ? 'Approvals by product' : 'Conversion by product'}</h3>
                  <p>{role === 'UNDERWRITER'
                    ? 'Approved reviews as a share of your completed reviews in the selected period.'
                    : 'Converted outcomes as a share of leads created in the selected cohort.'}</p>
                </div>
              </div>
              <ProductBreakdown rows={data.productBreakdown} outcomeLabel={role === 'UNDERWRITER' ? 'approved' : 'converted'} />
            </section>
          </div>
          <p className="lf-analytics-data-note">
            Date filters define recipient and lead cohorts for campaign funnel metrics; underwriting KPIs use review dates.
            Activity charts use event dates. Provider send acceptance does not confirm inbox delivery; delivery is counted
            only when SES/Mailpit records a delivery status.
          </p>
        </>
      )}
    </section>
  );
}
