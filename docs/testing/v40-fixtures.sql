-- Synthetic psql fixtures for V40_POSTGRES_VALIDATION.md only.
-- Run only against the disposable database created by that procedure.
INSERT INTO companies (name) VALUES ('V40 tenant A') RETURNING id
\gset company_a_
INSERT INTO companies (name) VALUES ('V40 tenant B') RETURNING id
\gset company_b_

INSERT INTO orders (company_id, status, order_date, product_name)
VALUES (:'company_a_id', 'CREATED', DATE '2026-01-01', 'A first order') RETURNING id
\gset order_a_first_
INSERT INTO orders (company_id, status, order_date, product_name)
VALUES (:'company_a_id', 'CREATED', DATE '2026-01-02', 'A no activity') RETURNING id
\gset order_a_none_
INSERT INTO orders (company_id, status, order_date, product_name)
VALUES (:'company_b_id', 'CREATED', DATE '2026-01-03', 'B valid order') RETURNING id
\gset order_b_valid_

INSERT INTO order_activities (order_id, activity_type, actor_username, activity_at, company_id)
VALUES (:'order_a_first_id', 'CREATED', 'v40-fixture', TIMESTAMP '2026-01-04 12:00:00', :'company_a_id');
INSERT INTO order_activities (order_id, activity_type, actor_username, activity_at, company_id)
VALUES (:'order_a_first_id', 'CREATED', 'v40-fixture', TIMESTAMP '2026-01-03 12:00:00', :'company_a_id');
-- Same order ID but foreign company: it must not influence tenant A's backfill.
INSERT INTO order_activities (order_id, activity_type, actor_username, activity_at, company_id)
VALUES (:'order_a_first_id', 'CREATED', 'v40-fixture', TIMESTAMP '2026-01-01 12:00:00', :'company_b_id');
INSERT INTO order_activities (order_id, activity_type, actor_username, activity_at, company_id)
VALUES (:'order_b_valid_id', 'CREATED', 'v40-fixture', TIMESTAMP '2026-01-05 12:00:00', :'company_b_id');

SELECT 'tenant A first order' AS fixture, id, company_id, product_name
FROM orders WHERE id = :'order_a_first_id'
UNION ALL
SELECT 'tenant A missing activity', id, company_id, product_name
FROM orders WHERE id = :'order_a_none_id'
UNION ALL
SELECT 'tenant B valid activity', id, company_id, product_name
FROM orders WHERE id = :'order_b_valid_id';
