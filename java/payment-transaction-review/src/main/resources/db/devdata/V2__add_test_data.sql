-- DEV FIXTURES ONLY (defect 27, full fix). This file is NOT a production migration: it
-- lives outside db/migration and is applied only when the dev profile is active
-- (application-dev.properties adds db/devdata to the Flyway locations). Production runs
-- db/migration only, so these rows never reach a production database. The automated
-- tests do not use these rows either; each test seeds its own data.
INSERT INTO transactions (merchant_id, reference, amount, fee, currency, captured_amount, refunded_amount, settled_amount, status, card_token, card_last_four, card_holder, version, created_at)
VALUES ('merchant-a', 'order-1001', 49.99, 1.75, 'EUR', 0, 0, 0, 'AUTHORIZED', 'tok_seed_a1', '1111', 'Test Holder One', 0, '2026-11-01 09:15:00'),
       ('merchant-a', 'order-1002', 0.30, 0.31, 'EUR', 0.30, 0, 0, 'CAPTURED', 'tok_seed_a1', '1111', 'Test Holder One', 0, '2026-11-02 10:30:00'),
       ('merchant-a', 'order-1003', 120.00, 3.78, 'EUR', 120.00, 0, 0, 'CAPTURED', 'tok_seed_a2', '4444', 'Test Holder Two', 0, '2026-11-03 14:05:00'),
       ('merchant-b', 'order-1001', 250.00, 7.55, 'EUR', 250.00, 0, 0, 'CAPTURED', 'tok_seed_b1', '5556', 'Test Holder Three', 0, '2026-11-03 16:45:00'),
       ('merchant-b', 'order-2002', 15000, 435.30, 'JPY', 0, 0, 0, 'AUTHORIZED', 'tok_seed_b1', '5556', 'Test Holder Three', 0, '2026-11-04 08:20:00');
