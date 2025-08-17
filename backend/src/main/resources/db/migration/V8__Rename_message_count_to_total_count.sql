-- Rename message_count column to total_count in mailboxes table
-- Version: 8.0
-- Author: Workith Mail Team

-- Rename the column in mailboxes table
ALTER TABLE mailboxes RENAME COLUMN message_count TO total_count;

-- Update the trigger function to use the new column name
CREATE OR REPLACE FUNCTION update_mailbox_counts()
RETURNS TRIGGER AS $$
BEGIN
    IF TG_OP = 'INSERT' THEN
        -- Increment total count
        UPDATE mailboxes 
        SET total_count = total_count + 1,
            unread_count = CASE WHEN NOT NEW.is_read THEN unread_count + 1 ELSE unread_count END
        WHERE id = NEW.mailbox_id;
        RETURN NEW;
    ELSIF TG_OP = 'UPDATE' THEN
        -- Handle read status change
        IF OLD.is_read != NEW.is_read THEN
            UPDATE mailboxes 
            SET unread_count = CASE 
                WHEN NEW.is_read THEN unread_count - 1 
                ELSE unread_count + 1 
            END
            WHERE id = NEW.mailbox_id;
        END IF;
        RETURN NEW;
    ELSIF TG_OP = 'DELETE' THEN
        -- Decrement total count
        UPDATE mailboxes 
        SET total_count = total_count - 1,
            unread_count = CASE WHEN NOT OLD.is_read THEN unread_count - 1 ELSE unread_count END
        WHERE id = OLD.mailbox_id;
        RETURN OLD;
    END IF;
    RETURN NULL;
END;
$$ language 'plpgsql';