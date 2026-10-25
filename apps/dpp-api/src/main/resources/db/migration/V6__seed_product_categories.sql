INSERT INTO product_categories (
    id,
    code,
    name,
    is_active
)
VALUES (
           gen_random_uuid(),
           'BATTERY',
           'Battery',
           TRUE
       );