-- Seed data: fictional bakery stores. Addresses and phone numbers are invented placeholders.
INSERT INTO stores (slug, name, address_line_1, address_line_2, city, state, postal_code, phone,
                    latitude, longitude, pickup_enabled, delivery_enabled)
VALUES ('bakeby-indiranagar', 'Bakeby Indiranagar', '12, 100 Feet Road', 'Indiranagar', 'Bengaluru',
        'Karnataka', '560038', '+91 80 5550 0101', 12.978400, 77.640800, TRUE, TRUE),
       ('bakeby-bandra', 'Bakeby Bandra', '24, Hill Road', NULL, 'Mumbai',
        'Maharashtra', '400050', '+91 22 5550 0102', 19.059600, 72.829500, TRUE, FALSE),
       ('bakeby-connaught-place', 'Bakeby Connaught Place', '8, Block F, Connaught Place', NULL,
        'New Delhi', 'Delhi', '110001', '+91 11 5550 0103', NULL, NULL, FALSE, TRUE);
