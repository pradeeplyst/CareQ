-- liquibase formatted sql
-- changeset antigravity:003_add_user_schema

-- User table is defined in 001_initial_schema.sql. This file adds role-specific profiles.

CREATE TABLE IF NOT EXISTS patients (
    id UUID PRIMARY KEY,
    user_id UUID UNIQUE NOT NULL,
    organization_id UUID NOT NULL,
    medical_record_number VARCHAR(50) UNIQUE,
    phn VARCHAR(50), -- Personal Health Number / Health Card Number
    dob DATE,
    gender VARCHAR(20),
    marital_status VARCHAR(20),
    
    -- Referral Information
    referring_physician VARCHAR(200),
    referral_date DATE,
    
    -- Delegate Information
    delegate_first_name VARCHAR(100),
    delegate_last_name VARCHAR(100),
    delegate_email VARCHAR(255),
    delegate_phone VARCHAR(20),
    delegate_relationship VARCHAR(100),
    delegate_access_level VARCHAR(50),
    
    -- Support Requests
    interpreter_requested BOOLEAN DEFAULT FALSE,
    delegate_support_requested BOOLEAN DEFAULT FALSE,

    -- Status
    deceased BOOLEAN DEFAULT FALSE,
    deceased_date TIMESTAMP,
    
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_patient_user FOREIGN KEY (user_id) REFERENCES app."user" (id) ON DELETE CASCADE
);

-- Separate Table for Medical Profile (1:1 with Patient)
CREATE TABLE IF NOT EXISTS patient_medical_profile (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    patient_id UUID UNIQUE NOT NULL,
    
    -- Emergency Contact
    emergency_contact_name VARCHAR(200),
    emergency_contact_phone VARCHAR(20),
    emergency_contact_relation VARCHAR(100),
    
    -- Vitals
    height VARCHAR(20),
    weight VARCHAR(20),
    blood_type VARCHAR(10),
    
    -- Lifestyle
    smoking_status VARCHAR(50),
    alcohol_use VARCHAR(50),
    exercise_frequency VARCHAR(50),
    
    -- History (Text Blobs)
    current_medications TEXT,
    allergies TEXT,
    family_history TEXT,
    additional_notes TEXT,
    
    -- Other fields
    conditions_other TEXT,
    surgeries_other TEXT,
    
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_medical_profile_patient FOREIGN KEY (patient_id) REFERENCES patients (id) ON DELETE CASCADE
);

-- Relational Table for Conditions (1:Many)
CREATE TABLE IF NOT EXISTS patient_conditions (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    patient_id UUID NOT NULL,
    condition_name VARCHAR(255) NOT NULL,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_condition_patient FOREIGN KEY (patient_id) REFERENCES patients (id) ON DELETE CASCADE
);

-- Relational Table for Surgeries (1:Many)
CREATE TABLE IF NOT EXISTS patient_surgeries (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    patient_id UUID NOT NULL,
    surgery_name VARCHAR(255) NOT NULL,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_surgery_patient FOREIGN KEY (patient_id) REFERENCES patients (id) ON DELETE CASCADE
);

CREATE TABLE IF NOT EXISTS practitioners (
    id UUID PRIMARY KEY,
    user_id UUID UNIQUE NOT NULL,
    organization_id UUID NOT NULL,
    
    -- Professional Info
    license_number VARCHAR(100),
    qualification TEXT,
    specialty VARCHAR(100),
    phn VARCHAR(50),
    
    active BOOLEAN DEFAULT TRUE,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_practitioner_user FOREIGN KEY (user_id) REFERENCES app."user" (id) ON DELETE CASCADE
);

CREATE INDEX IF NOT EXISTS idx_patient_org ON patients(organization_id);
CREATE INDEX IF NOT EXISTS idx_practitioner_org ON practitioners(organization_id);
CREATE INDEX IF NOT EXISTS idx_med_profile_patient ON patient_medical_profile(patient_id);
CREATE INDEX IF NOT EXISTS idx_conditions_patient ON patient_conditions(patient_id);
CREATE INDEX IF NOT EXISTS idx_surgeries_patient ON patient_surgeries(patient_id);
