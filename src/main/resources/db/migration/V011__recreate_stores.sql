-- Replaces the feature-001 stores table (BIGINT ids, 3 placeholder rows from V010) with the
-- reworked design: UUIDv7 ids, store code, locality, email, timezone, opened_on.
-- Catalog data is seed-only and nothing references stores yet, so the table is recreated
-- rather than altered. V012 reseeds it.
DROP TABLE stores; -- allow-destructive: seed-only catalog table, recreated below and reseeded by V012

CREATE TABLE stores (
    id                UUID          NOT NULL DEFAULT uuidv7(),

    -- Store identity
    code              VARCHAR(30)   NOT NULL,
    name              VARCHAR(150)  NOT NULL,
    slug              VARCHAR(150)  NOT NULL,
    description       TEXT          NULL,

    -- Contact information
    phone             VARCHAR(20)   NOT NULL,
    email             VARCHAR(255)  NULL,

    -- Address information
    address_line_1    VARCHAR(255)  NOT NULL,
    address_line_2    VARCHAR(255)  NULL,
    locality          VARCHAR(100)  NOT NULL,
    city              VARCHAR(100)  NOT NULL,
    state             VARCHAR(100)  NOT NULL,
    postal_code       VARCHAR(6)    NOT NULL,
    country_code      CHAR(2)       NOT NULL DEFAULT 'IN',

    -- Geographic information
    latitude          NUMERIC(9, 6) NOT NULL,
    longitude         NUMERIC(9, 6) NOT NULL,
    timezone          VARCHAR(50)   NOT NULL DEFAULT 'Asia/Kolkata',

    -- Fulfillment capabilities
    supports_pickup   BOOLEAN       NOT NULL DEFAULT TRUE,
    supports_delivery BOOLEAN       NOT NULL DEFAULT TRUE,

    -- Store lifecycle
    is_active         BOOLEAN       NOT NULL DEFAULT TRUE,
    opened_on         DATE          NULL,

    -- Audit information
    created_at        TIMESTAMPTZ   NOT NULL DEFAULT now(),
    updated_at        TIMESTAMPTZ   NOT NULL DEFAULT now(),

    -- Keys
    CONSTRAINT pk_stores PRIMARY KEY (id),
    CONSTRAINT uq_stores_code UNIQUE (code),
    CONSTRAINT uq_stores_slug UNIQUE (slug),

    -- Checks
    CONSTRAINT ck_stores_name_not_blank CHECK (length(trim(name)) > 0),
    CONSTRAINT ck_stores_code_format CHECK (code ~ '^[A-Z0-9]+(-[A-Z0-9]+)*$'),
    CONSTRAINT ck_stores_slug_format CHECK (slug ~ '^[a-z0-9]+(-[a-z0-9]+)*$'),
    CONSTRAINT ck_stores_postal_code CHECK (postal_code ~ '^[1-9][0-9]{5}$'),
    CONSTRAINT ck_stores_country_code CHECK (country_code = 'IN'),
    CONSTRAINT ck_stores_latitude CHECK (latitude BETWEEN -90 AND 90),
    CONSTRAINT ck_stores_longitude CHECK (longitude BETWEEN -180 AND 180)
);

CREATE INDEX idx_stores_active_city ON stores (lower(city)) WHERE is_active = TRUE;
CREATE INDEX idx_stores_active_locality ON stores (lower(locality)) WHERE is_active = TRUE;
CREATE INDEX idx_stores_postal_code ON stores (postal_code);
