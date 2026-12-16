-- Approved vendors need a kitchen row for discovery and admin content moderation.
-- Use the latest approved application when a vendor has more than one approved record.
INSERT INTO kitchens (
    owner_user_id,
    name,
    phone_number,
    neighborhood_area,
    primary_category,
    bio
)
SELECT
    approved.user_id,
    approved.kitchen_name,
    approved.phone_number,
    approved.neighborhood_area,
    approved.primary_category,
    approved.kitchen_bio
FROM (
    SELECT
        application.user_id,
        application.kitchen_name,
        application.phone_number,
        application.neighborhood_area,
        application.primary_category,
        application.kitchen_bio,
        ROW_NUMBER() OVER (
            PARTITION BY application.user_id
            ORDER BY COALESCE(application.reviewed_at, application.updated_at) DESC,
                     application.created_at DESC,
                     application.id DESC
        ) AS application_rank
    FROM vendor_applications application
    WHERE application.status = 'APPROVED'
) approved
LEFT JOIN kitchens existing ON existing.owner_user_id = approved.user_id
WHERE approved.application_rank = 1
  AND existing.id IS NULL;

-- Match the entity's default payment method for kitchens created by the backfill.
INSERT IGNORE INTO kitchen_payment_methods (kitchen_id, payment_method)
SELECT kitchen.id, 'CASH_ON_DELIVERY'
FROM kitchens kitchen
WHERE NOT EXISTS (
    SELECT 1
    FROM kitchen_payment_methods payment_method
    WHERE payment_method.kitchen_id = kitchen.id
);
