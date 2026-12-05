CREATE TABLE vehicle_documents (
    id UUID PRIMARY KEY,
    vehicle_id BIGINT NOT NULL REFERENCES vehicles(id),
    owner_user_email VARCHAR(80) NOT NULL REFERENCES app_users(user_email),
    type VARCHAR(32) NOT NULL,
    document_number VARCHAR(64),
    vehicle_registration_number VARCHAR(64),
    issue_date DATE,
    expiry_date DATE,
    storage_provider VARCHAR(32) NOT NULL,
    storage_bucket VARCHAR(100) NOT NULL,
    storage_key VARCHAR(100) NOT NULL,
    original_filename VARCHAR(255) NOT NULL,
    content_type VARCHAR(64) NOT NULL,
    file_size_bytes BIGINT NOT NULL,
    status VARCHAR(24) NOT NULL DEFAULT 'PENDING_UPLOAD',
    version BIGINT NOT NULL DEFAULT 0,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT ck_vehicle_documents_type CHECK (
        type IN ('REGISTRATION_CERTIFICATE', 'FITNESS_CERTIFICATE',
                 'TAX_TOKEN', 'INSURANCE', 'ROUTE_PERMIT')
    ),
    CONSTRAINT ck_vehicle_documents_status CHECK (
        status IN ('PENDING_UPLOAD', 'ACTIVE', 'DELETE_PENDING')
    ),
    CONSTRAINT ck_vehicle_documents_dates CHECK (
        issue_date IS NULL OR expiry_date IS NULL OR expiry_date >= issue_date
    ),
    CONSTRAINT ck_vehicle_documents_content_type CHECK (
        content_type IN ('application/pdf', 'image/jpeg', 'image/png')
    ),
    CONSTRAINT ck_vehicle_documents_file_size CHECK (
        file_size_bytes > 0 AND file_size_bytes <= 3145728
    ),
    CONSTRAINT ck_vehicle_documents_provider CHECK (
        storage_provider ~ '^[A-Z][A-Z0-9_]{0,31}$'
    ),
    CONSTRAINT ck_vehicle_documents_bucket CHECK (length(btrim(storage_bucket)) > 0),
    CONSTRAINT ck_vehicle_documents_filename CHECK (length(btrim(original_filename)) > 0),
    CONSTRAINT ck_vehicle_documents_key CHECK (
        storage_key ~ '^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}\.(pdf|jpg|png)$'
    ),
    CONSTRAINT ck_vehicle_documents_version CHECK (version >= 0),
    CONSTRAINT uq_vehicle_documents_storage_object UNIQUE (
        storage_provider, storage_bucket, storage_key
    )
);

CREATE INDEX ix_vehicle_documents_vehicle ON vehicle_documents (vehicle_id);

CREATE INDEX ix_vehicle_documents_owner_vehicle_status
    ON vehicle_documents (owner_user_email, vehicle_id, status, created_at DESC);

CREATE INDEX ix_vehicle_documents_status_updated
    ON vehicle_documents (status, updated_at);
