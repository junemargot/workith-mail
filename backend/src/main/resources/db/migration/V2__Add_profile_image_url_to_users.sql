-- Add profile_image_url column to users table for OAuth2 profile images
ALTER TABLE users 
ADD COLUMN profile_image_url VARCHAR(500);

-- Add comment to explain the column
COMMENT ON COLUMN users.profile_image_url IS 'OAuth2 profile image URL from Google/other providers';

-- Update existing users with avatar_url as profile_image_url if needed
UPDATE users 
SET profile_image_url = avatar_url 
WHERE avatar_url IS NOT NULL AND profile_image_url IS NULL;