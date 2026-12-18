INSERT INTO charity_partners (name, branch_area, city, latitude, longitude, contact_phone, is_verified, is_active)
SELECT 'Resala Charity', 'Sidi Gaber', 'Alexandria', 31.219400, 29.942000, '19450', TRUE, TRUE
FROM DUAL
WHERE NOT EXISTS (
    SELECT 1 FROM charity_partners WHERE name = 'Resala Charity' AND branch_area = 'Sidi Gaber'
);

INSERT INTO charity_partners (name, branch_area, city, latitude, longitude, contact_phone, is_verified, is_active)
SELECT 'Egyptian Food Bank', 'Alexandria Hub', 'Alexandria', 31.209800, 29.924500, '16060', TRUE, TRUE
FROM DUAL
WHERE NOT EXISTS (
    SELECT 1 FROM charity_partners WHERE name = 'Egyptian Food Bank' AND branch_area = 'Alexandria Hub'
);

INSERT INTO charity_partners (name, branch_area, city, latitude, longitude, contact_phone, is_verified, is_active)
SELECT 'Orman Association', 'Smouha', 'Alexandria', 31.214500, 29.956200, '19455', TRUE, TRUE
FROM DUAL
WHERE NOT EXISTS (
    SELECT 1 FROM charity_partners WHERE name = 'Orman Association' AND branch_area = 'Smouha'
);

INSERT INTO charity_partners (name, branch_area, city, latitude, longitude, contact_phone, is_verified, is_active)
SELECT 'Al-Qaed Ibrahim Community Table', 'Raml Station', 'Alexandria', 31.200900, 29.903200, NULL, TRUE, TRUE
FROM DUAL
WHERE NOT EXISTS (
    SELECT 1 FROM charity_partners WHERE name = 'Al-Qaed Ibrahim Community Table' AND branch_area = 'Raml Station'
);
