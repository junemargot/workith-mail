-- Mail Filters and Rules Schema
-- Version: 3.0
-- Author: Workith Mail Team

-- Mail filters table
CREATE TABLE mail_filters (
    id UUID PRIMARY KEY DEFAULT uuid_generate_v4(),
    user_id UUID NOT NULL,
    name VARCHAR(100) NOT NULL,
    description TEXT,
    is_active BOOLEAN DEFAULT TRUE,
    priority INTEGER DEFAULT 0, -- Lower number = higher priority
    apply_to_existing BOOLEAN DEFAULT FALSE, -- Apply to existing emails
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
);

-- Filter conditions table
CREATE TABLE filter_conditions (
    id UUID PRIMARY KEY DEFAULT uuid_generate_v4(),
    filter_id UUID NOT NULL,
    condition_type VARCHAR(50) NOT NULL, -- 'FROM', 'TO', 'SUBJECT', 'BODY', 'ATTACHMENT', 'SIZE'
    operator VARCHAR(20) NOT NULL, -- 'EQUALS', 'CONTAINS', 'STARTS_WITH', 'ENDS_WITH', 'GREATER_THAN', 'LESS_THAN', 'EXISTS'
    value VARCHAR(1000), -- The value to match against
    case_sensitive BOOLEAN DEFAULT FALSE,
    is_regex BOOLEAN DEFAULT FALSE,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    FOREIGN KEY (filter_id) REFERENCES mail_filters(id) ON DELETE CASCADE,
    CHECK (condition_type IN ('FROM', 'TO', 'CC', 'BCC', 'SUBJECT', 'BODY', 'ATTACHMENT', 'SIZE', 'IMPORTANCE', 'HAS_ATTACHMENT')),
    CHECK (operator IN ('EQUALS', 'CONTAINS', 'STARTS_WITH', 'ENDS_WITH', 'GREATER_THAN', 'LESS_THAN', 'EXISTS', 'NOT_EQUALS', 'NOT_CONTAINS'))
);

-- Filter condition groups (for AND/OR logic)
CREATE TABLE filter_condition_groups (
    id UUID PRIMARY KEY DEFAULT uuid_generate_v4(),
    filter_id UUID NOT NULL,
    group_operator VARCHAR(5) DEFAULT 'AND', -- 'AND' or 'OR'
    parent_group_id UUID, -- For nested conditions
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    FOREIGN KEY (filter_id) REFERENCES mail_filters(id) ON DELETE CASCADE,
    FOREIGN KEY (parent_group_id) REFERENCES filter_condition_groups(id) ON DELETE CASCADE,
    CHECK (group_operator IN ('AND', 'OR'))
);

-- Link conditions to groups
CREATE TABLE filter_condition_group_members (
    id UUID PRIMARY KEY DEFAULT uuid_generate_v4(),
    group_id UUID NOT NULL,
    condition_id UUID NOT NULL,
    sort_order INTEGER DEFAULT 0,
    FOREIGN KEY (group_id) REFERENCES filter_condition_groups(id) ON DELETE CASCADE,
    FOREIGN KEY (condition_id) REFERENCES filter_conditions(id) ON DELETE CASCADE,
    UNIQUE(group_id, condition_id)
);

-- Filter actions table
CREATE TABLE filter_actions (
    id UUID PRIMARY KEY DEFAULT uuid_generate_v4(),
    filter_id UUID NOT NULL,
    action_type VARCHAR(50) NOT NULL, -- 'MOVE_TO_FOLDER', 'ADD_LABEL', 'MARK_READ', 'MARK_STARRED', 'DELETE', 'FORWARD', 'AUTO_REPLY'
    action_value VARCHAR(1000), -- Folder ID, label name, forward email, etc.
    sort_order INTEGER DEFAULT 0,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    FOREIGN KEY (filter_id) REFERENCES mail_filters(id) ON DELETE CASCADE,
    CHECK (action_type IN ('MOVE_TO_FOLDER', 'ADD_LABEL', 'MARK_READ', 'MARK_STARRED', 'DELETE', 'FORWARD', 'AUTO_REPLY', 'MARK_SPAM', 'SKIP_INBOX'))
);

-- Filter execution logs
CREATE TABLE filter_execution_logs (
    id UUID PRIMARY KEY DEFAULT uuid_generate_v4(),
    filter_id UUID NOT NULL,
    message_id UUID NOT NULL,
    executed_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    actions_applied TEXT, -- JSON array of applied actions
    execution_time_ms INTEGER DEFAULT 0,
    FOREIGN KEY (filter_id) REFERENCES mail_filters(id) ON DELETE CASCADE,
    FOREIGN KEY (message_id) REFERENCES messages(id) ON DELETE CASCADE
);

-- Create indexes for better performance
CREATE INDEX idx_mail_filters_user_id ON mail_filters(user_id);
CREATE INDEX idx_mail_filters_active ON mail_filters(is_active);
CREATE INDEX idx_mail_filters_priority ON mail_filters(user_id, priority, is_active);

CREATE INDEX idx_filter_conditions_filter_id ON filter_conditions(filter_id);
CREATE INDEX idx_filter_conditions_type ON filter_conditions(condition_type);

CREATE INDEX idx_filter_condition_groups_filter_id ON filter_condition_groups(filter_id);
CREATE INDEX idx_filter_condition_groups_parent ON filter_condition_groups(parent_group_id);

CREATE INDEX idx_filter_condition_group_members_group ON filter_condition_group_members(group_id);
CREATE INDEX idx_filter_condition_group_members_condition ON filter_condition_group_members(condition_id);

CREATE INDEX idx_filter_actions_filter_id ON filter_actions(filter_id);
CREATE INDEX idx_filter_actions_type ON filter_actions(action_type);

CREATE INDEX idx_filter_execution_logs_filter_id ON filter_execution_logs(filter_id);
CREATE INDEX idx_filter_execution_logs_message_id ON filter_execution_logs(message_id);
CREATE INDEX idx_filter_execution_logs_executed_at ON filter_execution_logs(executed_at DESC);

-- Create triggers for updated_at columns
CREATE TRIGGER update_mail_filters_updated_at BEFORE UPDATE ON mail_filters FOR EACH ROW EXECUTE FUNCTION update_updated_at_column();

-- Add some default system filters for common use cases
INSERT INTO mail_filters (id, user_id, name, description, is_active, priority) VALUES
    ('00000000-0000-0000-0000-000000000001', '00000000-0000-0000-0000-000000000001', 'Spam Detection', 'Automatically detect and move spam emails', TRUE, 1000),
    ('00000000-0000-0000-0000-000000000002', '00000000-0000-0000-0000-000000000001', 'Newsletter Filter', 'Filter newsletters to specific folder', FALSE, 500);

-- Create function to get next filter priority
CREATE OR REPLACE FUNCTION get_next_filter_priority(p_user_id UUID)
RETURNS INTEGER AS $$
DECLARE
    max_priority INTEGER;
BEGIN
    SELECT COALESCE(MAX(priority), 0) + 100 INTO max_priority
    FROM mail_filters 
    WHERE user_id = p_user_id;
    
    RETURN max_priority;
END;
$$ language 'plpgsql';

-- Create function to apply filters to a message
CREATE OR REPLACE FUNCTION apply_message_filters(p_message_id UUID)
RETURNS JSON AS $$
DECLARE
    message_record RECORD;
    filter_record RECORD;
    applied_actions JSON[] := '{}';
    action_record RECORD;
    filter_matched BOOLEAN;
    result JSON;
BEGIN
    -- Get the message
    SELECT * INTO message_record FROM messages WHERE id = p_message_id;
    
    IF NOT FOUND THEN
        RETURN json_build_object('success', false, 'error', 'Message not found');
    END IF;
    
    -- Get active filters for the user ordered by priority
    FOR filter_record IN 
        SELECT * FROM mail_filters 
        WHERE user_id = message_record.user_id 
        AND is_active = TRUE 
        ORDER BY priority ASC, created_at ASC
    LOOP
        -- Check if filter conditions match (simplified version)
        filter_matched := TRUE; -- This would contain complex condition checking logic
        
        IF filter_matched THEN
            -- Apply filter actions
            FOR action_record IN 
                SELECT * FROM filter_actions 
                WHERE filter_id = filter_record.id 
                ORDER BY sort_order ASC
            LOOP
                -- Apply the action based on action_type
                CASE action_record.action_type
                    WHEN 'MARK_READ' THEN
                        UPDATE messages SET is_read = TRUE WHERE id = p_message_id;
                        applied_actions := applied_actions || json_build_object('type', 'MARK_READ');
                    
                    WHEN 'MARK_STARRED' THEN
                        UPDATE messages SET is_starred = TRUE WHERE id = p_message_id;
                        applied_actions := applied_actions || json_build_object('type', 'MARK_STARRED');
                    
                    WHEN 'MOVE_TO_FOLDER' THEN
                        UPDATE messages SET mailbox_id = action_record.action_value::UUID WHERE id = p_message_id;
                        applied_actions := applied_actions || json_build_object('type', 'MOVE_TO_FOLDER', 'value', action_record.action_value);
                    
                    -- Add more action types as needed
                    ELSE
                        -- Log unknown action type
                        NULL;
                END CASE;
            END LOOP;
            
            -- Log filter execution
            INSERT INTO filter_execution_logs (filter_id, message_id, actions_applied)
            VALUES (filter_record.id, p_message_id, array_to_json(applied_actions));
        END IF;
    END LOOP;
    
    result := json_build_object(
        'success', true, 
        'message_id', p_message_id,
        'applied_actions', array_to_json(applied_actions)
    );
    
    RETURN result;
END;
$$ language 'plpgsql';