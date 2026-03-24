-- liquibase formatted sql

-- changeset careq:008_create_scheduling_tables
CREATE TABLE IF NOT EXISTS app.t_slots (
    id UUID PRIMARY KEY,
    doctor_id VARCHAR(255),
    nurse_id VARCHAR(255),
    date DATE NOT NULL,
    start_time TIME NOT NULL,
    end_time TIME NOT NULL,
    status VARCHAR(50) NOT NULL,
    locked_by VARCHAR(255),
    lock_expiry_time TIMESTAMP,
    booked_by VARCHAR(255)
);

CREATE TABLE IF NOT EXISTS app.t_round_robin_index (
    role VARCHAR(50) PRIMARY KEY,
    last_index INTEGER NOT NULL DEFAULT -1
);
