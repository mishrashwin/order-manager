-- Persist the system creation instant separately from the business order date.
ALTER TABLE orders ADD COLUMN created_at TIMESTAMP WITH TIME ZONE;

-- V14 stores activity_at as TIMESTAMP WITHOUT TIME ZONE. Interpret historical audit
-- timestamps as UTC, matching the application's UTC OffsetDateTime creation strategy.
UPDATE orders o
SET created_at = activity.created_at AT TIME ZONE 'UTC'
FROM (
    SELECT order_id, company_id, MIN(activity_at) AS created_at
    FROM order_activities
    WHERE activity_type = 'CREATED'
    GROUP BY order_id, company_id
) activity
WHERE activity.order_id = o.id
  AND activity.company_id = o.company_id;
