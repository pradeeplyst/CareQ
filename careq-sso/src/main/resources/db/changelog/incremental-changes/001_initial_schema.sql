-- ============================================
-- CareQ Database Schema
-- Admin-Driven User Management System
-- ============================================

-- Create and set schema
CREATE SCHEMA IF NOT EXISTS app;
SET search_path TO app;

-- Enable UUID extension
CREATE EXTENSION IF NOT EXISTS "pgcrypto";

-- ============================================
-- ORGANIZATIONS
-- ============================================
CREATE TABLE organization (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    name VARCHAR(255) NOT NULL,
    code VARCHAR(50) UNIQUE NOT NULL,
    
    -- Location
    address VARCHAR(500),
    city VARCHAR(100),
    province VARCHAR(100),
    postal_code VARCHAR(10),
    country VARCHAR(100) DEFAULT 'Canada',
    
    -- Contact
    phone_number VARCHAR(20),
    email VARCHAR(255),
    
    -- Status
    is_active BOOLEAN DEFAULT true,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX idx_organization_code ON organization(code);

-- ============================================
-- SYSTEM CONFIGURATION (Dynamic Variables)
-- ============================================
CREATE TABLE system_config (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    organization_id UUID NOT NULL,
    
    -- Configuration Key-Value
    config_key VARCHAR(100) NOT NULL,  -- e.g., ORG_NAME, DOMAIN_LINK, SUPPORT_EMAIL, etc.
    config_value TEXT NOT NULL,
    description TEXT,
    
    -- Category for grouping
    category VARCHAR(50) DEFAULT 'GENERAL',  -- GENERAL, EMAIL, BRANDING, etc.
    
    -- Data Type (for validation)
    data_type VARCHAR(20) DEFAULT 'STRING',  -- STRING, URL, EMAIL, NUMBER, BOOLEAN
    
    -- Status
    is_active BOOLEAN DEFAULT true,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    
    UNIQUE(organization_id, config_key),
    FOREIGN KEY (organization_id) REFERENCES organization(id) ON DELETE CASCADE
);

CREATE INDEX idx_system_config_org ON system_config(organization_id);
CREATE INDEX idx_system_config_key ON system_config(config_key);
CREATE INDEX idx_system_config_category ON system_config(category);


-- ============================================
-- USERS (Core Identity & Registration)
-- ============================================
CREATE TABLE "user" (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    
    -- Profile Information (Registration Fields)
    first_name VARCHAR(100) NOT NULL,
    last_name VARCHAR(100) NOT NULL,
    email VARCHAR(255),
    phone_number VARCHAR(20) NOT NULL,
    
    -- Role: PATIENT, DOCTOR, CLINICAL_STAFF, ADMIN, MOI
    role VARCHAR(50) NOT NULL,
    status VARCHAR(50),
    
    -- Verification and Status
    email_verified BOOLEAN DEFAULT false,
    admin_approved BOOLEAN DEFAULT true,
    setup_completed BOOLEAN DEFAULT false,
    require_password_update BOOLEAN DEFAULT false,
    is_active BOOLEAN DEFAULT true,
    
    -- Timestamps
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    
    UNIQUE(email),
    UNIQUE(phone_number),
    CHECK (email IS NOT NULL OR phone_number IS NOT NULL)
);

-- ============================================
-- USER INFO (Contact & Address Details)
-- ============================================
CREATE TABLE user_info (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id UUID UNIQUE NOT NULL,

    -- Address Info
    address VARCHAR(500) DEFAULT '',
    city VARCHAR(100) NOT NULL DEFAULT 'Unknown',
    province VARCHAR(100) NOT NULL DEFAULT 'AB',
    postal_code VARCHAR(20) NOT NULL DEFAULT '',

    -- Timestamps
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,

    FOREIGN KEY (user_id) REFERENCES "user"(id) ON DELETE CASCADE
);

-- ============================================
-- USER CONFIGURATION (Accessibility, Communication, Security)
-- ============================================
CREATE TABLE user_configuration (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id UUID UNIQUE NOT NULL,

    -- Accessibility Preferences
    font_size VARCHAR(20) DEFAULT 'medium',
    language_preference VARCHAR(50) DEFAULT 'English',
    interpreter_requested BOOLEAN DEFAULT false,
    delegate_support_requested BOOLEAN DEFAULT false,
    
    -- Communication Preferences
    email_notifications BOOLEAN DEFAULT true,
    sms_notifications BOOLEAN DEFAULT false,
    appointment_reminders BOOLEAN DEFAULT true,
    result_alerts BOOLEAN DEFAULT true,

    -- Security Preferences
    otp_email_enabled BOOLEAN DEFAULT true,
    otp_sms_enabled BOOLEAN DEFAULT true,
    delete_reason TEXT,

    -- Timestamps
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,

    FOREIGN KEY (user_id) REFERENCES "user"(id) ON DELETE CASCADE
);

-- Trigger initialization removed as it is now handled by Java Application
-- to avoid unique constraint conflicts during User creation.

CREATE INDEX idx_user_email ON "user"(email);
CREATE INDEX idx_user_phone ON "user"(phone_number);
CREATE INDEX idx_user_role ON "user"(role);
CREATE INDEX idx_user_info_user_id ON user_info(user_id);
CREATE INDEX idx_user_config_user_id ON user_configuration(user_id);

-- ============================================
-- NOTIFICATION TYPES (Email/SMS Categories)
-- ============================================
CREATE TABLE notification_type (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    
    -- Type Details
    type_code VARCHAR(50) UNIQUE NOT NULL,  -- SET_PASSWORD, EMAIL_VERIFICATION, PASSWORD_RESET, etc.
    type_name VARCHAR(100) NOT NULL,
    description TEXT,
    
    -- Category
    category VARCHAR(50) NOT NULL,  -- EMAIL, SMS, PUSH
    
    -- Status
    is_active BOOLEAN DEFAULT true,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX idx_notification_type_code ON notification_type(type_code);
CREATE INDEX idx_notification_type_category ON notification_type(category);

-- ============================================
-- NOTIFICATION TEMPLATES (Email/SMS Templates)
-- ============================================
CREATE TABLE notification_template (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    notification_type_id UUID NOT NULL,
    
    -- Template Details
    template_name VARCHAR(100) NOT NULL,
    subject VARCHAR(255),  -- For emails
    body_template TEXT NOT NULL,  -- Template with placeholders like {{name}}, {ORG_NAME}, etc.
    
    -- Template Variables (JSON array of variable names)
    variables JSONB,  -- e.g., ["name", "firstName", "resetLink"]
    
    -- Version Control
    version INTEGER DEFAULT 1,
    is_active BOOLEAN DEFAULT true,
    
    -- Timestamps
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    
    FOREIGN KEY (notification_type_id) REFERENCES notification_type(id) ON DELETE CASCADE
);

CREATE INDEX idx_notification_template_type ON notification_template(notification_type_id);
CREATE INDEX idx_notification_template_active ON notification_template(is_active);

-- ============================================
-- USER AUDIT LOG (Security & Activity Tracking)
-- ============================================
CREATE TABLE user_audit (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    
    -- User Information
    user_id UUID,  -- NULL for failed attempts
    email VARCHAR(255),
    phone_number VARCHAR(20),
    
    -- Action Details
    action VARCHAR(50) NOT NULL,  -- USER_CREATED, LOGIN, LOGOUT, PASSWORD_SET, PASSWORD_RESET, etc.
    role VARCHAR(50),  -- Role attempted/assigned
    
    -- Request Information
    ip_address VARCHAR(45) NOT NULL,  -- Supports IPv6
    user_agent TEXT,
    
    -- Result
    status VARCHAR(50) NOT NULL,  -- SUCCESS, FAILED, REJECTED, INVALID_CREDENTIALS, etc.
    failure_reason TEXT,
    
    -- Timestamps
    attempted_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    
    FOREIGN KEY (user_id) REFERENCES "user"(id) ON DELETE SET NULL
);

CREATE INDEX idx_user_audit_user_id ON user_audit(user_id);
CREATE INDEX idx_user_audit_email ON user_audit(email);
CREATE INDEX idx_user_audit_phone ON user_audit(phone_number);
CREATE INDEX idx_user_audit_action ON user_audit(action);
CREATE INDEX idx_user_audit_ip ON user_audit(ip_address);
CREATE INDEX idx_user_audit_status ON user_audit(status);
CREATE INDEX idx_user_audit_attempted_at ON user_audit(attempted_at);
