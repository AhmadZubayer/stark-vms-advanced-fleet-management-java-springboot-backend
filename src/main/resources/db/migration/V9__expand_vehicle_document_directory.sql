ALTER TABLE vehicle_documents DROP CONSTRAINT ck_vehicle_documents_type;
ALTER TABLE vehicle_documents ADD CONSTRAINT ck_vehicle_documents_type CHECK (
    type IN ('REGISTRATION_CERTIFICATE', 'FITNESS_CERTIFICATE', 'TAX_TOKEN',
             'INSURANCE', 'ROUTE_PERMIT', 'OTHER')
);

CREATE INDEX ix_vehicle_documents_owner_expiry
    ON vehicle_documents (owner_user_email, expiry_date, id) WHERE status = 'ACTIVE';
