/**
 * Idempotent demo data seeder for LeadFlow (local Docker or hosted EC2/RDS).
 *
 * Usage (PowerShell):
 *   $env:BASE_URL="http://16.179.171.109"
 *   $env:ADMIN_EMAIL="<your-admin-email>"
 *   $env:ADMIN_PASSWORD="<your-admin-password>"
 *   $env:DEMO_STAFF_PASSWORD="<password-for-demo-staff>"
 *   npm run seed:demo
 */

const baseUrl = (process.env.BASE_URL || 'http://localhost:5173').replace(/\/+$/, '');
const apiBase = (process.env.API_BASE_URL || `${baseUrl}/api`).replace(/\/+$/, '');
const adminEmail = process.env.ADMIN_EMAIL || 'admin@leadflow.local';
const adminPassword = process.env.ADMIN_PASSWORD || 'LeadFlow@123';
const staffPassword = process.env.DEMO_STAFF_PASSWORD || 'LeadFlow@123';

async function api(path, { method = 'GET', token, body, isFormData = false } = {}) {
  const headers = {};
  if (token) headers.Authorization = `Bearer ${token}`;
  if (body && !isFormData) headers['Content-Type'] = 'application/json';

  const res = await fetch(`${apiBase}${path}`, {
    method,
    headers,
    body: body ? (isFormData ? body : JSON.stringify(body)) : undefined,
  });
  const text = await res.text();
  let json = null;
  try {
    json = text ? JSON.parse(text) : null;
  } catch {
    json = text;
  }
  if (!res.ok) {
    throw new Error(`${method} ${path} failed (${res.status}): ${JSON.stringify(json)}`);
  }
  return json;
}

async function login(email, password) {
  const data = await api('/auth/login', { method: 'POST', body: { email, password } });
  return data.token;
}

async function ensureUser(adminToken, userSpec) {
  try {
    return await login(userSpec.email, staffPassword);
  } catch {
    await api('/users', {
      method: 'POST',
      token: adminToken,
      body: { ...userSpec, password: staffPassword },
    });
    return await login(userSpec.email, staffPassword);
  }
}

async function main() {
  console.log(`Seeding LeadFlow demo data against ${apiBase} ...`);
  const adminToken = await login(adminEmail, adminPassword);

  const mmToken = await ensureUser(adminToken, {
    fullName: 'Maya MarketingHead',
    email: 'marketing.manager@leadflow.local',
    phone: '+919000000002',
    role: 'MARKETING_MANAGER',
  });
  const cmToken = await ensureUser(adminToken, {
    fullName: 'Rohan CampaignLead',
    email: 'campaign.manager1@leadflow.local',
    phone: '+919000000003',
    role: 'CAMPAIGN_MANAGER',
  });
  const agent1Token = await ensureUser(adminToken, {
    fullName: 'Arjun Agent',
    email: 'agent1@leadflow.local',
    phone: '+919000000005',
    role: 'SALES_AGENT',
  });
  await ensureUser(adminToken, {
    fullName: 'Sneha Agent',
    email: 'agent2@leadflow.local',
    phone: '+919000000006',
    role: 'SALES_AGENT',
  });
  const uwToken = await ensureUser(adminToken, {
    fullName: 'Underwriter Priya',
    email: 'underwriter@leadflow.local',
    phone: '+919000000008',
    role: 'UNDERWRITER',
  });

  const demoCampaigns = [
    {
      name: 'Health Shield Family Protection 2026',
      productCode: 'HEALTH',
      budget: 350000,
      startDate: '2026-01-01',
      endDate: '2026-12-31',
      description: 'Cashless hospitalization and preventive wellness cover for families.',
    },
    {
      name: 'Motor Protect Zero-Dep Drive 2026',
      productCode: 'MOTOR',
      budget: 220000,
      startDate: '2026-01-01',
      endDate: '2026-12-31',
      description: 'Comprehensive IDV protection with 24x7 roadside assistance.',
    },
    {
      name: 'Life Secure Term Assurance 2026',
      productCode: 'LIFE',
      budget: 500000,
      startDate: '2026-01-01',
      endDate: '2026-12-31',
      description: 'High-cover pure term life protection for long-term family security.',
    },
  ];

  const existing = await api('/campaigns?size=50', { token: cmToken });
  const existingNames = new Set((existing.items || []).map((c) => c.name));
  const activeCampaigns = [...(existing.items || []).filter((c) => c.status === 'ACTIVE')];

  for (const spec of demoCampaigns) {
    if (existingNames.has(spec.name)) continue;
    const created = await api('/campaigns', { method: 'POST', token: cmToken, body: spec });
    await api(`/campaigns/${created.id}/submit`, { method: 'POST', token: cmToken });
    await api(`/campaigns/${created.id}/approve`, { method: 'POST', token: mmToken });
    const activated = await api(`/campaigns/${created.id}/activate`, { method: 'POST', token: mmToken });
    activeCampaigns.push(activated);

    const csv = [
      'full_name,email,phone,age,state,postal_code',
      `Aarav Mehta,aarav.${created.id}@example.com,+919810000${String(created.id).padStart(3, '0')},34,MH,400001`,
      `Divya Nair,divya.${created.id}@example.com,+919820000${String(created.id).padStart(3, '0')},44,KA,560001`,
    ].join('\n');
    const form = new FormData();
    form.append('file', new Blob([csv], { type: 'text/csv' }), `demo-${created.campaignCode}.csv`);
    await api(`/campaigns/${created.id}/imports`, { method: 'POST', token: cmToken, body: form, isFormData: true });
    console.log(`Activated campaign & uploaded CSV: ${activated.campaignCode}`);
  }

  for (const camp of activeCampaigns.slice(0, 3)) {
    const suffix = String(Date.now()).slice(-6);
    await api(`/public/campaigns/${encodeURIComponent(camp.campaignCode)}/inquire`, {
      method: 'POST',
      body: {
        fullName: `Demo Prospect ${camp.productCode}`,
        email: `prospect.${camp.productCode.toLowerCase()}.${suffix}@example.com`,
        phone: `+9197${suffix}${String(camp.id % 100).padStart(2, '0')}`.slice(0, 13),
        age: 38,
        coverageAmount: 500000,
        consentGiven: true,
      },
    });
  }

  // Generate at least one quote and conversion for Agent 1 if leads exist
  const agentLeads = await api('/leads?size=10', { token: agent1Token });
  for (const lead of (agentLeads.items || []).slice(0, 2)) {
    if (lead.status === 'NEW' || lead.status === 'CONTACTED') {
      const quote = await api(`/leads/${lead.id}/quotes`, {
        method: 'POST',
        token: agent1Token,
        body: { coverageAmount: 500000, customerAge: lead.contactAge || 38 },
      });
      if (quote.status === 'PENDING_UNDERWRITING') {
        await api(`/quotes/${quote.id}/underwriting-decision`, {
          method: 'POST',
          token: uwToken,
          body: { decision: 'APPROVED', reason: 'Demo underwriting approval' },
        });
      }
      await api(`/leads/${lead.id}/convert`, {
        method: 'POST',
        token: agent1Token,
        body: { quoteId: quote.id },
      });
      break;
    }
  }

  console.log('Demo data seeding complete!');
}

main().catch((err) => {
  console.error(err);
  process.exit(1);
});
