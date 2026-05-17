-- Phone inventory schema
CREATE TABLE products (
    id                 BINARY(16)      NOT NULL,
    sku                VARCHAR(64)     NOT NULL,
    name               VARCHAR(160)    NOT NULL,
    brand              VARCHAR(80)     NOT NULL,
    model              VARCHAR(120)    NOT NULL,
    device_type        VARCHAR(32)     NOT NULL,
    color              VARCHAR(64)     NOT NULL,
    storage_gb         INT             NOT NULL,
    price              DECIMAL(12, 2)  NOT NULL,
    quantity_available INT             NOT NULL,
    reorder_threshold  INT             NOT NULL,
    active             BOOLEAN         NOT NULL DEFAULT TRUE,
    version            BIGINT          NOT NULL DEFAULT 0,
    created_at         TIMESTAMP(6)    NOT NULL,
    updated_at         TIMESTAMP(6)    NOT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uq_products_sku (sku),
    KEY idx_products_active (active),
    KEY idx_products_brand_model (brand, model)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE inventory_adjustments (
    id          BINARY(16)    NOT NULL,
    product_id  BINARY(16)    NOT NULL,
    delta       INT           NOT NULL,
    reason      VARCHAR(32)   NOT NULL,
    note        VARCHAR(500),
    actor       VARCHAR(120)  NOT NULL,
    created_at  TIMESTAMP(6)  NOT NULL,
    PRIMARY KEY (id),
    KEY idx_adjustments_product (product_id, created_at),
    CONSTRAINT fk_adjustments_product FOREIGN KEY (product_id) REFERENCES products(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE app_users (
    id            BINARY(16)    NOT NULL,
    username      VARCHAR(64)   NOT NULL,
    password_hash VARCHAR(120)  NOT NULL,
    enabled       BOOLEAN       NOT NULL DEFAULT TRUE,
    created_at    TIMESTAMP(6)  NOT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uq_app_users_username (username)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE app_user_roles (
    user_id BINARY(16)  NOT NULL,
    role    VARCHAR(32) NOT NULL,
    PRIMARY KEY (user_id, role),
    CONSTRAINT fk_user_roles_user FOREIGN KEY (user_id) REFERENCES app_users(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
