CREATE TABLE product (
    id INT NOT NULL AUTO_INCREMENT,
    name VARCHAR(255),
    description VARCHAR(255),
    brand VARCHAR(255),
    price DECIMAL(38,2),
    category VARCHAR(255),
    release_date DATETIME(6),
    product_available BIT(1),
    stock_quantity INT,
    image_name VARCHAR(255),
    image_type VARCHAR(255),
    image_data LONGBLOB,
    PRIMARY KEY (id)
) ENGINE=InnoDB;
