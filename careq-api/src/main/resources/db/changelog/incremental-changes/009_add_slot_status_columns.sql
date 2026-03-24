-- liquibase formatted sql

-- changeset careq:009_add_slot_status_columns
ALTER TABLE app.t_slots ADD COLUMN nurse_status VARCHAR(50);
ALTER TABLE app.t_slots ADD COLUMN patient_status VARCHAR(50);
