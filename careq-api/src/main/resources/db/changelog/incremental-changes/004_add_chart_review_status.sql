-- changeset admin:004_add_chart_review_status
ALTER TABLE app.t_meeting_metadata ADD COLUMN chart_review_status VARCHAR(50) DEFAULT 'PENDING';
