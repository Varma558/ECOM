-- 1. Update existing products to match exact frontend category names
UPDATE product SET category = 'Mobile' WHERE id IN (1, 2);
UPDATE product SET category = 'Headphone' WHERE id = 3;
UPDATE product SET category = 'Laptop' WHERE id = 4;
UPDATE product SET category = 'Fashion' WHERE id = 5;
UPDATE product SET category = 'Electronics' WHERE id IN (6, 7);
UPDATE product SET category = 'Toys' WHERE id = 8;
UPDATE product SET name = 'LEGO Technic Super Car', brand = 'LEGO', description = 'Buildable 1:8 scale sports car model kit' WHERE id = 8;

-- 2. Populate image_name, image_type, and a valid 1x1 PNG binary in image_data so frontend image requests succeed
UPDATE product
SET
    image_name = CONCAT('product_', id, '.png'),
    image_type = 'image/png',
    image_data = UNHEX('89504E470D0A1A0A0000000D4948445200000001000000010802000000907753DE0000000C4944415408D763F8CFC000000301010018DD8DB00000000049454E44AE426082')
WHERE image_data IS NULL;
