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
const seedCampaignCount = Math.max(1, Number(process.env.SEED_CAMPAIGNS || 6));
const seedLeadsPerCampaign = Math.max(1, Number(process.env.SEED_LEADS_PER_CAMPAIGN || 5));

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
  const cmToken = await ensureUser(mmToken, {
    fullName: 'Rohan CampaignLead',
    email: 'campaign.manager1@leadflow.local',
    phone: '+919000000003',
    role: 'CAMPAIGN_MANAGER',
  });
  const agent1Token = await ensureUser(mmToken, {
    fullName: 'Arjun Agent',
    email: 'agent1@leadflow.local',
    phone: '+919000000005',
    role: 'SALES_AGENT',
  });
  await ensureUser(mmToken, {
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

  const baseTemplates = [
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
    {
      name: 'Senior Care Health Advantage 2026',
      productCode: 'HEALTH',
      budget: 420000,
      startDate: '2026-01-01',
      endDate: '2026-12-31',
      description: 'Dedicated critical illness and annual health checkup cover for seniors.',
    },
    {
      name: 'EV & Fleet Motor Shield 2026',
      productCode: 'MOTOR',
      budget: 280000,
      startDate: '2026-01-01',
      endDate: '2026-12-31',
      description: 'Battery, charger, and zero-depreciation coverage for electric vehicles.',
    },
    {
      name: 'Young Earner Term Guard 2026',
      productCode: 'LIFE',
      budget: 310000,
      startDate: '2026-01-01',
      endDate: '2026-12-31',
      description: 'Affordable pure term cover with accidental disability rider.',
    },
  ];

  const demoCampaigns = Array.from({ length: seedCampaignCount }, (_, idx) => {
    const tpl = baseTemplates[idx % baseTemplates.length];
    return idx < baseTemplates.length
      ? tpl
      : { ...tpl, name: `${tpl.name} #${idx + 1}` };
  });

  const existing = await api('/campaigns?size=100', { token: cmToken });
  const existingNames = new Set((existing.items || []).map((c) => c.name));
  const activeCampaigns = [...(existing.items || []).filter((c) => c.status === 'ACTIVE')];
  const newlyCreatedCampaigns = [];

  for (const spec of demoCampaigns) {
    if (existingNames.has(spec.name)) continue;
    const created = await api('/campaigns', { method: 'POST', token: cmToken, body: spec });
    await api(`/campaigns/${created.id}/submit`, { method: 'POST', token: cmToken });
    await api(`/campaigns/${created.id}/approve`, { method: 'POST', token: mmToken });
    const activated = await api(`/campaigns/${created.id}/activate`, { method: 'POST', token: mmToken });
    activeCampaigns.push(activated);
    newlyCreatedCampaigns.push(activated);

    const csv = [
      'full_name,email,phone,age,state,postal_code',
      `Aarav Mehta,aarav.${created.id}@example.com,+9198100${String(created.id).padStart(5, '0')},34,MH,400001`,
      `Divya Nair,divya.${created.id}@example.com,+9198200${String(created.id).padStart(5, '0')},44,KA,560001`,
      `Riya Kapoor,riya.${created.id}@example.com,+9198300${String(created.id).padStart(5, '0')},29,DL,110001`,
      `Duplicate Contact,aarav.${created.id}@example.com,+9198100${String(created.id).padStart(5, '0')},34,MH,400001`,
      `Invalid Row,bad-email,+9198400${String(created.id).padStart(5, '0')},30,TN,600001`,
    ].join('\n');
    const form = new FormData();
    form.append('file', new Blob([csv], { type: 'text/csv' }), `demo-${created.campaignCode}.csv`);
    await api(`/campaigns/${created.id}/imports`, { method: 'POST', token: cmToken, body: form, isFormData: true });
    console.log(`Activated campaign & uploaded CSV: ${activated.campaignCode}`);
  }

  const firstNames = ['Ananya', 'Vikram', 'Neha', 'Karthik', 'Pooja', 'Siddharth', 'Isha', 'Rohan'];
  const lastNames = ['Sharma', 'Verma', 'Iyer', 'Patel', 'Reddy', 'Joshi', 'Kulkarni', 'Menon'];

  const targetCampaigns = newlyCreatedCampaigns.length > 0 ? newlyCreatedCampaigns : activeCampaigns.slice(0, seedCampaignCount);
  let rateLimited = false;
  for (const camp of targetCampaigns) {
    if (rateLimited) break;
    for (let i = 0; i < seedLeadsPerCampaign; i++) {
      const uid = `${camp.id}${i}${String(Date.now()).slice(-4)}`;
      const fullName = `${firstNames[(camp.id + i) % firstNames.length]} ${lastNames[(camp.id + i * 2) % lastNames.length]}`;
      try {
        await api(`/public/campaigns/${encodeURIComponent(camp.campaignCode)}/inquire`, {
          method: 'POST',
          body: {
            fullName,
            email: `lead.${camp.productCode.toLowerCase()}.${uid}@example.com`,
            phone: `+919${String(uid).padStart(9, '0').slice(-9)}`,
            age: 26 + ((camp.id + i * 5) % 30),
            coverageAmount: 250000 + i * 125000,
            consentGiven: true,
          },
        });
      } catch (err) {
        if (String(err.message).includes('(429)')) {
          console.log('Public inquiry rate limit reached; continuing with quotes and conversions...');
          rateLimited = true;
          break;
        }
        throw err;
      }
    }
  }

  // Generate quotes, underwriting decisions (both APPROVED & REJECTED), and conversions across agents
  const agent2Token = await login('agent2@leadflow.local', staffPassword);
  for (const [idx, token] of [agent1Token, agent2Token].entries()) {
    const agentLeads = await api('/leads?size=20', { token });
    let converted = 0;
    let rejected = 0;
    for (const lead of agentLeads.items || []) {
      if (lead.status !== 'NEW' && lead.status !== 'CONTACTED') continue;
      const quote = await api(`/leads/${lead.id}/quotes`, {
        method: 'POST',
        token,
        body: { coverageAmount: 550000, customerAge: lead.contactAge || 42 },
      });
      if (quote.status === 'PENDING_UNDERWRITING') {
        if (rejected < 1 && idx === 1) {
          await api(`/quotes/${quote.id}/underwriting-decision`, {
            method: 'POST',
            token: uwToken,
            body: { decision: 'REJECTED', reason: 'Demo risk review: coverage exceeds age band limit.' },
          });
          rejected++;
          continue;
        }
        await api(`/quotes/${quote.id}/underwriting-decision`, {
          method: 'POST',
          token: uwToken,
          body: { decision: 'APPROVED', reason: 'Demo underwriting approval' },
        });
      }
      if (converted < 3) {
        await api(`/leads/${lead.id}/convert`, {
          method: 'POST',
          token,
          body: { quoteId: quote.id },
        });
        converted++;
      }
    }
  }

  console.log('Demo data seeding complete!');
}

main().catch((err) => {
  console.error(err);
  process.exit(1);
});
