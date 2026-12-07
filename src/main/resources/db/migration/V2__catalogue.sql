-- Revenue source and sub-source catalogue with tariff version 1.
-- RATES, GFS CODES AND LEGAL REFERENCES ARE PLACEHOLDERS: confirm with TANROADS Finance
-- and replace through a new tariff version (never by editing these rows in production).

INSERT INTO revenue_source (code, name) VALUES
 ('RR', 'Road reserve use'),
 ('AL', 'Axle load control'),
 ('MT', 'Materials testing'),
 ('MX', 'Material extraction'),
 ('DR', 'Damage recovery'),
 ('OT', 'Other fees');

INSERT INTO sub_source (source_id, code, name, billing_unit, frequency, due_days, fund, gfs_code, gepg_code,
                        refundable, system_generated, status, created_by, approved_by)
SELECT r.id, v.code, v.name, v.unit, v.freq, v.due, v.fund, 'TBC', 'TRD-' || REPLACE(v.code, '-', ''),
       v.refundable, v.sys, v.status, 'system', 'system'
FROM (VALUES
 ('RR', 'RR-01', 'Billboard and advertisement',            'm² per year',        'Annual',         30, 'OWN_SOURCE', FALSE, FALSE, 'ACTIVE'),
 ('RR', 'RR-02', 'Utility wayleave, along the road',       'metre per year',     'Annual',         30, 'OWN_SOURCE', FALSE, FALSE, 'ACTIVE'),
 ('RR', 'RR-03', 'Utility road crossing',                  'per crossing',       'One-off',        30, 'OWN_SOURCE', FALSE, FALSE, 'ACTIVE'),
 ('RR', 'RR-04', 'Road cutting reinstatement deposit',     'm² of cut',          'One-off',        14, 'OWN_SOURCE', TRUE,  FALSE, 'ACTIVE'),
 ('RR', 'RR-05', 'Access and junction permit',             'per access point',   'One-off',        30, 'OWN_SOURCE', FALSE, FALSE, 'ACTIVE'),
 ('RR', 'RR-06', 'Temporary occupation',                   'm² × days',          'Per occupation', 14, 'OWN_SOURCE', FALSE, FALSE, 'ACTIVE'),
 ('RR', 'RR-07', 'Permit application and inspection fee',  'per application',    'One-off',         7, 'OWN_SOURCE', FALSE, FALSE, 'ACTIVE'),
 ('RR', 'RR-08', 'Encroachment penalty and removal cost',  'TZS assessed',       'Per case',       30, 'OWN_SOURCE', FALSE, FALSE, 'ACTIVE'),
 ('AL', 'AL-01', 'Overload fee',                           'kg over limit',      'Per weighing',   14, 'ROADS_FUND', FALSE, FALSE, 'ACTIVE'),
 ('AL', 'AL-02', 'Abnormal and special load permit',       'per permit',         'Per trip',        7, 'ROADS_FUND', FALSE, FALSE, 'ACTIVE'),
 ('AL', 'AL-03', 'Late payment penalty on overload fee',   '% of unpaid fee per month', 'Monthly', 14, 'ROADS_FUND', FALSE, TRUE,  'ACTIVE'),
 ('MT', 'MT-01', 'Laboratory soil and gravel tests',       'per test per sample','Per request',    14, 'OWN_SOURCE', FALSE, FALSE, 'ACTIVE'),
 ('MT', 'MT-02', 'Aggregate and asphalt tests',            'per test per sample','Per request',    14, 'OWN_SOURCE', FALSE, FALSE, 'ACTIVE'),
 ('MT', 'MT-03', 'Concrete tests',                         'per cube or core',   'Per request',    14, 'OWN_SOURCE', FALSE, FALSE, 'ACTIVE'),
 ('MT', 'MT-04', 'Field tests (DCP, density, coring)',     'per test point',     'Per request',    14, 'OWN_SOURCE', FALSE, FALSE, 'ACTIVE'),
 ('MT', 'MT-05', 'Mix design',                             'per design',         'Per request',    14, 'OWN_SOURCE', FALSE, FALSE, 'ACTIVE'),
 ('MT', 'MT-06', 'Mobilisation and field trip',            'per trip or per km', 'Per request',    14, 'OWN_SOURCE', FALSE, FALSE, 'ACTIVE'),
 ('MX', 'MX-01', 'Gravel from borrow pits',                'm³',                 'Monthly',        30, 'OWN_SOURCE', FALSE, FALSE, 'ACTIVE'),
 ('MX', 'MX-02', 'Sand',                                   'm³',                 'Monthly',        30, 'OWN_SOURCE', FALSE, FALSE, 'ACTIVE'),
 ('MX', 'MX-03', 'Aggregate and quarry stone',             'm³',                 'Monthly',        30, 'OWN_SOURCE', FALSE, FALSE, 'ACTIVE'),
 ('DR', 'DR-01', 'Damage to road furniture',               'TZS assessed',       'Per incident',   30, 'OWN_SOURCE', FALSE, FALSE, 'ACTIVE'),
 ('DR', 'DR-02', 'Damage to pavement or structures',       'TZS assessed',       'Per incident',   30, 'OWN_SOURCE', FALSE, FALSE, 'ACTIVE'),
 ('OT', 'OT-01', 'Tender documents',                       'per set',            'Per sale',        0, 'OWN_SOURCE', FALSE, FALSE, 'ACTIVE'),
 ('OT', 'OT-02', 'Design and drawing review',              'per submission',     'Per request',    14, 'OWN_SOURCE', FALSE, FALSE, 'ACTIVE'),
 ('OT', 'OT-03', 'Survey data, maps and reports',          'per item',           'Per request',     7, 'OWN_SOURCE', FALSE, FALSE, 'ACTIVE'),
 ('OT', 'OT-04', 'Tolls, where TANROADS collects',         'per passage',        'Per passage',     0, 'ROADS_FUND', FALSE, FALSE, 'SUSPENDED')
) AS v (src, code, name, unit, freq, due, fund, refundable, sys, status)
JOIN revenue_source r ON r.code = v.src;

INSERT INTO tariff_version (sub_source_id, version_no, legal_basis, effective_from, status, created_by, approved_by)
SELECT id, 1, 'GN No. ___ of 20__ (placeholder, to confirm)', DATE '2025-07-01', 'APPROVED', 'system', 'system'
FROM sub_source;

INSERT INTO rate_line (tariff_version_id, rate_class, unit_rate)
SELECT t.id, v.rate_class, v.unit_rate
FROM (VALUES
 ('RR-01', 'Urban prime', 60000), ('RR-01', 'Urban', 40000), ('RR-01', 'Peri-urban', 25000), ('RR-01', 'Rural', 12000),
 ('RR-02', 'Urban', 1500), ('RR-02', 'Rural', 800),
 ('RR-03', 'Trunk road', 500000), ('RR-03', 'Regional road', 300000),
 ('RR-04', 'Paved surface', 120000), ('RR-04', 'Gravel surface', 40000),
 ('RR-05', 'Commercial or filling station', 1500000), ('RR-05', 'Residential', 200000),
 ('RR-06', 'Urban', 1000), ('RR-06', 'Rural', 500),
 ('RR-07', 'Standard', 100000),
 ('RR-08', 'Assessed amount', 1),
 ('AL-01', 'Axle overload', 250), ('AL-01', 'Gross mass overload', 300),
 ('AL-02', 'Abnormal load', 500000), ('AL-02', 'Super load', 2000000),
 ('AL-03', 'Per month overdue', 2),
 ('MT-01', 'CBR', 120000), ('MT-01', 'Grading', 45000), ('MT-01', 'Atterberg limits', 40000), ('MT-01', 'Compaction (MDD/OMC)', 80000),
 ('MT-02', 'Los Angeles abrasion', 90000), ('MT-02', 'Aggregate crushing value', 70000), ('MT-02', 'Marshall test', 250000), ('MT-02', 'Bitumen extraction', 150000),
 ('MT-03', 'Cube crushing', 15000), ('MT-03', 'Core test', 60000),
 ('MT-04', 'DCP', 30000), ('MT-04', 'Field density', 40000), ('MT-04', 'Coring', 80000),
 ('MT-05', 'Concrete mix', 800000), ('MT-05', 'Asphalt mix', 1500000),
 ('MT-06', 'Per trip', 200000), ('MT-06', 'Per km', 2500),
 ('MX-01', 'Gravel', 2000), ('MX-02', 'Sand', 2500), ('MX-03', 'Aggregate', 4000),
 ('DR-01', 'Assessed amount', 1), ('DR-02', 'Assessed amount', 1),
 ('OT-01', 'Works tender', 300000), ('OT-01', 'Services tender', 100000),
 ('OT-02', 'Standard review', 500000),
 ('OT-03', 'Per item', 50000),
 ('OT-04', 'Light vehicle', 1500), ('OT-04', 'Heavy vehicle', 5000)
) AS v (code, rate_class, unit_rate)
JOIN sub_source s ON s.code = v.code
JOIN tariff_version t ON t.sub_source_id = s.id AND t.version_no = 1;
