-- ========================================================
-- Add Notification Type and Template for Account Deletion
-- ========================================================

SET search_path TO app;

-- 1. Insert Notification Type
INSERT INTO notification_type (type_code, type_name, description, category, is_active)
VALUES ('ACCOUNT_DELETION', 'Account Deletion', 'Email sent to user when they delete their account', 'EMAIL', true);

-- 2. Insert Notification Template
INSERT INTO notification_template (notification_type_id, template_name, subject, body_template, variables, version, is_active)
SELECT 
    id,
    'Default Account Deletion Template',
    'Account Deleted - ${ORG_NAME}',
    E'Hi {{firstName}},\n\nYour account has been deleted.\n\nThanks for being part of the careQ Team.\n\nBest regards,\n${ORG_NAME} Team',
    '["firstName"]'::jsonb,
    1,
    true
FROM notification_type WHERE type_code = 'ACCOUNT_DELETION';
