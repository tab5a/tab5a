-- Generalize charity_partners city default and seeded partners from Alexandria-only to Egypt-wide.
-- Leaves V41 and V42 untouched to preserve existing Flyway checksums.

ALTER TABLE charity_partners MODIFY COLUMN city VARCHAR(80) NOT NULL DEFAULT 'Egypt';

UPDATE charity_partners
SET branch_area = 'Nationwide',
    city = 'Egypt',
    latitude = NULL,
    longitude = NULL
WHERE name = 'Resala Charity'
  AND branch_area = 'Sidi Gaber'
  AND NOT EXISTS (
      SELECT 1 FROM (
          SELECT id FROM charity_partners WHERE name = 'Resala Charity' AND branch_area = 'Nationwide'
      ) AS existing_row
  );

UPDATE charity_partners
SET branch_area = 'Central Hub',
    city = 'Egypt',
    latitude = NULL,
    longitude = NULL
WHERE name = 'Egyptian Food Bank'
  AND branch_area = 'Alexandria Hub'
  AND NOT EXISTS (
      SELECT 1 FROM (
          SELECT id FROM charity_partners WHERE name = 'Egyptian Food Bank' AND branch_area = 'Central Hub'
      ) AS existing_row
  );

UPDATE charity_partners
SET branch_area = 'Nationwide',
    city = 'Egypt',
    latitude = NULL,
    longitude = NULL
WHERE name = 'Orman Association'
  AND branch_area = 'Smouha'
  AND NOT EXISTS (
      SELECT 1 FROM (
          SELECT id FROM charity_partners WHERE name = 'Orman Association' AND branch_area = 'Nationwide'
      ) AS existing_row
  );

UPDATE charity_partners
SET name = 'Misr El Kheir Foundation',
    branch_area = 'Community Kitchens',
    city = 'Egypt',
    contact_phone = '16140',
    latitude = NULL,
    longitude = NULL
WHERE name = 'Al-Qaed Ibrahim Community Table'
  AND branch_area = 'Raml Station'
  AND NOT EXISTS (
      SELECT 1 FROM (
          SELECT id FROM charity_partners WHERE name = 'Misr El Kheir Foundation' AND branch_area = 'Community Kitchens'
      ) AS existing_row
  );
