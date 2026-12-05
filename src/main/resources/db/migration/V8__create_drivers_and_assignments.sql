CREATE TABLE drivers (
                         id                    BIGSERIAL PRIMARY KEY,
                         full_name             VARCHAR(150) NOT NULL,
                         phone                 VARCHAR(20)  NOT NULL,
                         email                 VARCHAR(150),
                         license_number        VARCHAR(50)  NOT NULL,
                         license_type          VARCHAR(30)  NOT NULL,
                         license_expiry_date   DATE         NOT NULL,
                         nid_number            VARCHAR(50),
                         date_of_birth         DATE,
                         address               TEXT,
                         status                VARCHAR(20)  NOT NULL DEFAULT 'ACTIVE',
                         photo_path            VARCHAR(500),
                         nid_document_path     VARCHAR(500),
                         license_document_path VARCHAR(500),
                         created_at            TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
                         updated_at            TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE UNIQUE INDEX uq_drivers_license_number ON drivers (lower(license_number));

CREATE TABLE vehicle_driver_assignments (
                                            id            BIGSERIAL PRIMARY KEY,
                                            vehicle_id    BIGINT    NOT NULL REFERENCES vehicles(id),
                                            driver_id     BIGINT    NOT NULL REFERENCES drivers(id),
                                            assigned_at   TIMESTAMP NOT NULL,
                                            unassigned_at TIMESTAMP,
                                            assigned_by   VARCHAR(80) REFERENCES app_users(user_email),
                                            note          VARCHAR(255)
);

-- one active assignment per vehicle, one per driver
CREATE UNIQUE INDEX uq_assignment_active_vehicle
    ON vehicle_driver_assignments (vehicle_id) WHERE unassigned_at IS NULL;
CREATE UNIQUE INDEX uq_assignment_active_driver
    ON vehicle_driver_assignments (driver_id) WHERE unassigned_at IS NULL;

CREATE INDEX idx_assign_vehicle ON vehicle_driver_assignments (vehicle_id, assigned_at);
CREATE INDEX idx_assign_driver  ON vehicle_driver_assignments (driver_id, assigned_at);
CREATE INDEX idx_drivers_name   ON drivers (lower(full_name));