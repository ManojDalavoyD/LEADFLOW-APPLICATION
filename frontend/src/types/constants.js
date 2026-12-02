export const ROLES = {
  ADMIN: 'ADMIN',
  MARKETING_MANAGER: 'MARKETING_MANAGER',
  CAMPAIGN_MANAGER: 'CAMPAIGN_MANAGER',
  SALES_AGENT: 'SALES_AGENT',
  UNDERWRITER: 'UNDERWRITER',
};

export const ROLE_HOME_ROUTES = {
  [ROLES.ADMIN]: '/admin',
  [ROLES.MARKETING_MANAGER]: '/marketing',
  [ROLES.CAMPAIGN_MANAGER]: '/campaigns',
  [ROLES.SALES_AGENT]: '/sales',
  [ROLES.UNDERWRITER]: '/underwriting',
};

export const PRODUCTS = ['HEALTH', 'MOTOR', 'LIFE'];

export const CAMPAIGN_STATUSES = [
  'DRAFT',
  'PENDING_APPROVAL',
  'REQUESTED_CHANGES',
  'APPROVED',
  'REJECTED',
  'ACTIVE',
  'COMPLETED',
  'CANCELLED',
];

export const EDITABLE_CAMPAIGN_STATUSES = ['DRAFT', 'REQUESTED_CHANGES'];

export const CAMPAIGN_STATUS_VARIANTS = {
  DRAFT: 'neutral',
  PENDING_APPROVAL: 'warning',
  REQUESTED_CHANGES: 'warning',
  APPROVED: 'info',
  REJECTED: 'danger',
  ACTIVE: 'success',
  COMPLETED: 'info',
  CANCELLED: 'danger',
};

export const LEAD_STATUSES = ['NEW', 'CONTACTED', 'QUOTED', 'CONVERTED', 'LOST'];

export const EDITABLE_LEAD_STATUSES = ['NEW', 'CONTACTED', 'QUOTED', 'LOST'];

export const LEAD_ACTIVITY_TYPES = ['CALL', 'NOTE', 'FOLLOW_UP', 'EMAIL', 'MEETING'];

export const LEAD_STATUS_VARIANTS = {
  NEW: 'info',
  CONTACTED: 'warning',
  QUOTED: 'info',
  CONVERTED: 'success',
  LOST: 'danger',
};

export const PRODUCT_BADGE_VARIANTS = {
  HEALTH: 'success',
  MOTOR: 'info',
  LIFE: 'warning',
};
