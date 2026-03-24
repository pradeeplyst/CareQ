-- liquibase formatted sql

-- changeset careq:001_create_meeting_tables
CREATE TABLE IF NOT EXISTS app.t_meeting_metadata (
    id UUID PRIMARY KEY,
    meeting_uuid VARCHAR(100) UNIQUE NOT NULL,
    meeting_id VARCHAR(50),
    topic VARCHAR(255),
    agenda TEXT,
    start_time VARCHAR(50),
    actual_start_time VARCHAR(50),
    actual_end_time VARCHAR(50),
    scheduled_time_range VARCHAR(100),
    booking_time VARCHAR(50),
    duration VARCHAR(50),
    host_email VARCHAR(255),
    created_by VARCHAR(255),
    join_url TEXT,
    status VARCHAR(50),
    transcript_sent BOOLEAN DEFAULT FALSE,
    is_notified BOOLEAN DEFAULT FALSE,
    created_at VARCHAR(50),
    updated_at VARCHAR(50)
);

CREATE TABLE IF NOT EXISTS app.t_meeting_participants (
    id UUID PRIMARY KEY,
    meeting_uuid VARCHAR(100) REFERENCES app.t_meeting_metadata(meeting_uuid),
    user_id VARCHAR(100),
    display_name VARCHAR(255),
    user_email VARCHAR(255),
    join_time VARCHAR(50),
    leave_time VARCHAR(50),
    duration VARCHAR(50),
    registrant_id VARCHAR(100),
    created_at VARCHAR(50)
);
