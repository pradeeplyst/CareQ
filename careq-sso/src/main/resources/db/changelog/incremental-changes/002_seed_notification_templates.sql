-- ============================================
-- Seed Data: Notification Types and Templates
-- ============================================

SET search_path TO app;

-- Insert Notification Types
INSERT INTO notification_type (type_code, type_name, description, category, is_active) VALUES
('SET_PASSWORD', 'Set Password', 'Email/SMS sent when admin creates user account - prompts user to set password', 'EMAIL', true),
('SET_PASSWORD_SMS', 'Set Password SMS', 'SMS sent when admin creates phone-only user account', 'SMS', true),
('EMAIL_VERIFICATION', 'Email Verification', 'Email sent to verify user email address', 'EMAIL', true),
('PASSWORD_RESET', 'Password Reset', 'Email/SMS sent for password reset requests', 'EMAIL', true),
('PASSWORD_RESET_SMS', 'Password Reset SMS', 'SMS sent for password reset for phone-only users', 'SMS', true);

-- ============================================
-- Insert Notification Templates
-- Templates support two types of variables:
-- 1. User Variables: {{variableName}} - Provided at runtime (e.g., {{firstName}}, {{resetLink}})
-- 2. System Config Variables: ${CONFIG_KEY} - Loaded from system_config table (e.g., ${ORG_NAME}, ${DOMAIN_LINK})
-- ============================================

-- 1. Set Password Email Template (for email-based users)
INSERT INTO notification_template (notification_type_id, template_name, subject, body_template, variables, version, is_active)
SELECT 
    id,
    'Default Set Password Template',
    'Welcome to ${ORG_NAME} - Your Temporary Password',
    E'Hi {{firstName}},\n\nYour account has been created by an administrator at ${ORG_NAME}.\n\nYour temporary password is: {{temporaryPassword}}\n\nPlease login and change your password immediately:\n{{loginUrl}}\n\nYour account details:\nEmail: {{email}}\n\nFor support, contact us at ${SUPPORT_EMAIL}\n\nBest regards,\n${ORG_NAME} Team',
    '["firstName", "temporaryPassword", "loginUrl", "email"]'::jsonb,
    1,
    true
FROM notification_type WHERE type_code = 'SET_PASSWORD';

-- 2. Set Password SMS Template (for phone-only users)
INSERT INTO notification_template (notification_type_id, template_name, subject, body_template, variables, version, is_active)
SELECT 
    id,
    'Default Set Password SMS Template',
    NULL,
    E'Welcome to ${ORG_NAME}! Your account has been created. Set your password: {{setPasswordLink}} (expires in 24h)',
    '["setPasswordLink"]'::jsonb,
    1,
    true
FROM notification_type WHERE type_code = 'SET_PASSWORD_SMS';

-- 3. Email Verification Template
INSERT INTO notification_template (notification_type_id, template_name, subject, body_template, variables, version, is_active)
SELECT 
    id,
    'Default Email Verification Template',
    'Verify Your Email - ${ORG_NAME}',
    E'Hi {{firstName}},\n\nPlease verify your email address by clicking the link below:\n{{verificationLink}}\n\nThis link expires in 24 hours.\n\nBest regards,\n${ORG_NAME} Team',
    '["firstName", "verificationLink"]'::jsonb,
    1,
    true
FROM notification_type WHERE type_code = 'EMAIL_VERIFICATION';

-- 4. Password Reset Email Template
INSERT INTO notification_template (notification_type_id, template_name, subject, body_template, variables, version, is_active)
SELECT 
    id,
    'Default Password Reset Template',
    'Reset Your ${ORG_NAME} Password',
    E'Hi {{firstName}},\n\nWe received a request to reset your password.\n\nClick the link below to reset your password:\n{{resetLink}}\n\nThis link expires in 1 hour.\n\nIf you didn''t request this, please ignore this email.\n\nBest regards,\n${ORG_NAME} Team',
    '["firstName", "resetLink"]'::jsonb,
    1,
    true
FROM notification_type WHERE type_code = 'PASSWORD_RESET';

-- 5. Password Reset SMS Template (for phone-only users)
INSERT INTO notification_template (notification_type_id, template_name, subject, body_template, variables, version, is_active)
SELECT 
    id,
    'Default Password Reset SMS Template',
    NULL,
    E'${ORG_NAME}: Reset your password: {{resetLink}} (expires in 1h). If you didn''t request this, ignore this message.',
    '["resetLink"]'::jsonb,
    1,
    true
FROM notification_type WHERE type_code = 'PASSWORD_RESET_SMS';
