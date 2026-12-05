CREATE TABLE tracked_vehicles (
    id BIGSERIAL PRIMARY KEY,
    vehicle_id BIGINT NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uq_tracked_vehicles_vehicle UNIQUE (vehicle_id),
    CONSTRAINT tracked_vehicles_vehicle_id_fkey
        FOREIGN KEY (vehicle_id) REFERENCES vehicles(id)
);
