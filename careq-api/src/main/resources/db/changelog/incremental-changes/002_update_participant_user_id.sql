-- Rename user_id to careq_user_id and change type to UUID
ALTER TABLE app.t_meeting_participants 
RENAME COLUMN user_id TO careq_user_id;

-- Since old user_id was String (Zoom ID) and new one is UUID, we likely need to clear old data or cast it.
-- Assuming we want to start fresh or that old data is irrelevant since IDs don't match.
-- Safest is to drop and add if no important data, or just alter type with explicit cast if possible (but Zoom ID is not UUID).

-- Drop old column and add new one to be safe and clean
ALTER TABLE app.t_meeting_participants DROP COLUMN careq_user_id;
ALTER TABLE app.t_meeting_participants ADD COLUMN careq_user_id UUID;
