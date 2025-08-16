-- Make message_id column nullable in attachments table
-- This allows independent file uploads that are not yet associated with a message
-- Phase 1 MVP requirement: Support file uploads before message composition is complete

-- Remove NOT NULL constraint from message_id column
ALTER TABLE attachments ALTER COLUMN message_id DROP NOT NULL;

-- Add comment to explain the change
COMMENT ON COLUMN attachments.message_id IS 'Message ID that this attachment belongs to. Can be NULL for standalone uploads that will be associated with a message later.';

-- Update existing attachments table description
COMMENT ON TABLE attachments IS 'File attachments for messages. Supports both inline and regular attachments. message_id can be NULL for standalone uploads (Phase 1 MVP feature).';