-- LeadFlow V2 Reference Data (Safe for all environments: products & baseline system_settings)

INSERT INTO products (product_code, product_name, description, is_active)
SELECT 'HEALTH', 'Health Shield Insurance', 'Comprehensive annual sum insured health coverage for individuals and families.', TRUE
WHERE NOT EXISTS (SELECT 1 FROM products WHERE product_code = 'HEALTH');

INSERT INTO products (product_code, product_name, description, is_active)
SELECT 'MOTOR', 'Motor Protect Insurance', 'Comprehensive motor coverage based on Insured Declared Value (IDV).', TRUE
WHERE NOT EXISTS (SELECT 1 FROM products WHERE product_code = 'MOTOR');

INSERT INTO products (product_code, product_name, description, is_active)
SELECT 'LIFE', 'Life Secure Term Plan', 'Pure term life protection with configurable sum assured.', TRUE
WHERE NOT EXISTS (SELECT 1 FROM products WHERE product_code = 'LIFE');

INSERT INTO system_settings (setting_key, setting_value, updated_by)
SELECT 'approval_thresholds',
       JSON_OBJECT('HEALTH', 25000.00, 'MOTOR', 20000.00, 'LIFE', 30000.00),
       NULL
WHERE NOT EXISTS (SELECT 1 FROM system_settings WHERE setting_key = 'approval_thresholds');

INSERT INTO system_settings (setting_key, setting_value, updated_by)
SELECT 'lead_round_robin_cursor',
       JSON_OBJECT('lastAssignedAgentId', NULL),
       NULL
WHERE NOT EXISTS (SELECT 1 FROM system_settings WHERE setting_key = 'lead_round_robin_cursor');

-- Baseline demo-ready pricing rules (Version 1)
INSERT INTO premium_rate_rules (
    product_id, age_min, age_max, coverage_min, coverage_max,
    base_premium, age_factor, coverage_factor, version, effective_from, effective_to, is_active
)
SELECT p.id, 18, 35, 100000.00, 1000000.00, 6500.00, 1.0000, 1.0000, 1, '2026-01-01', NULL, TRUE
FROM products p
WHERE p.product_code = 'HEALTH'
  AND NOT EXISTS (SELECT 1 FROM premium_rate_rules r WHERE r.product_id = p.id AND r.age_min = 18 AND r.version = 1);

INSERT INTO premium_rate_rules (
    product_id, age_min, age_max, coverage_min, coverage_max,
    base_premium, age_factor, coverage_factor, version, effective_from, effective_to, is_active
)
SELECT p.id, 36, 65, 100000.00, 2000000.00, 9500.00, 1.4500, 1.2500, 1, '2026-01-01', NULL, TRUE
FROM products p
WHERE p.product_code = 'HEALTH'
  AND NOT EXISTS (SELECT 1 FROM premium_rate_rules r WHERE r.product_id = p.id AND r.age_min = 36 AND r.version = 1);

INSERT INTO premium_rate_rules (
    product_id, age_min, age_max, coverage_min, coverage_max,
    base_premium, age_factor, coverage_factor, version, effective_from, effective_to, is_active
)
SELECT p.id, 18, 70, 100000.00, 2500000.00, 7200.00, 1.1500, 1.2000, 1, '2026-01-01', NULL, TRUE
FROM products p
WHERE p.product_code = 'MOTOR'
  AND NOT EXISTS (SELECT 1 FROM premium_rate_rules r WHERE r.product_id = p.id AND r.age_min = 18 AND r.version = 1);

INSERT INTO premium_rate_rules (
    product_id, age_min, age_max, coverage_min, coverage_max,
    base_premium, age_factor, coverage_factor, version, effective_from, effective_to, is_active
)
SELECT p.id, 18, 40, 500000.00, 10000000.00, 8000.00, 1.1000, 1.3500, 1, '2026-01-01', NULL, TRUE
FROM products p
WHERE p.product_code = 'LIFE'
  AND NOT EXISTS (SELECT 1 FROM premium_rate_rules r WHERE r.product_id = p.id AND r.age_min = 18 AND r.version = 1);

INSERT INTO premium_rate_rules (
    product_id, age_min, age_max, coverage_min, coverage_max,
    base_premium, age_factor, coverage_factor, version, effective_from, effective_to, is_active
)
SELECT p.id, 41, 65, 500000.00, 10000000.00, 12500.00, 1.5500, 1.5000, 1, '2026-01-01', NULL, TRUE
FROM products p
WHERE p.product_code = 'LIFE'
  AND NOT EXISTS (SELECT 1 FROM premium_rate_rules r WHERE r.product_id = p.id AND r.age_min = 41 AND r.version = 1);
