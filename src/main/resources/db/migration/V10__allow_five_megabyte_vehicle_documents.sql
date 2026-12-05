ALTER TABLE vehicle_documents DROP CONSTRAINT ck_vehicle_documents_file_size;

ALTER TABLE vehicle_documents
    ADD CONSTRAINT ck_vehicle_documents_file_size
    CHECK (file_size_bytes > 0 AND file_size_bytes <= 5242880);
