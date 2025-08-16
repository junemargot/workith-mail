-- Database initialization script
-- This script will be executed when the PostgreSQL container starts for the first time

-- Create extensions
CREATE EXTENSION IF NOT EXISTS "uuid-ossp";
CREATE EXTENSION IF NOT EXISTS "pg_trgm";

-- Create schemas
CREATE SCHEMA IF NOT EXISTS mail;
CREATE SCHEMA IF NOT EXISTS users;
CREATE SCHEMA IF NOT EXISTS files;

-- Grant permissions
GRANT ALL PRIVILEGES ON SCHEMA mail TO mail_user;
GRANT ALL PRIVILEGES ON SCHEMA users TO mail_user;
GRANT ALL PRIVILEGES ON SCHEMA files TO mail_user;

-- Create database user for application (if different from default)
-- Already created through environment variables

-- Create basic indexes for better performance
-- Note: Actual tables will be created by Flyway migrations

-- Create full-text search configuration for Korean text
-- CREATE TEXT SEARCH CONFIGURATION korean (COPY = simple);

COMMENT ON DATABASE mail_db IS 'Workith Mail System Database';

-- Log the initialization
DO $$
BEGIN
    RAISE NOTICE 'Database initialized successfully at %', NOW();
END $$;