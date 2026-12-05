CREATE TABLE maintenance_records (
                                     id               BIGSERIAL PRIMARY KEY,
                                     vehicle_id       BIGINT        NOT NULL REFERENCES vehicles(id),
                                     maintenance_date DATE          NOT NULL,
                                     type             VARCHAR(30)   NOT NULL,
                                     status           VARCHAR(20)   NOT NULL DEFAULT 'SCHEDULED',
                                     cost             NUMERIC(12,2) NOT NULL CHECK (cost >= 0),
                                     vendor_name      VARCHAR(150),
                                     notes            TEXT,
                                     created_at       TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP,
                                     updated_at       TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX idx_maint_vehicle_date ON maintenance_records (vehicle_id, maintenance_date);
CREATE INDEX idx_maint_status_date  ON maintenance_records (status, maintenance_date);