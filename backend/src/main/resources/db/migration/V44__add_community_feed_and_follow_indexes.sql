-- Indexes for Community feed audience filtering (Users vs Kitchens) and follow-request ordering.
CREATE INDEX idx_kitchens_active_owner ON kitchens (is_active, owner_user_id);
CREATE INDEX idx_user_follows_following_status_created ON user_follows (following_id, status, created_at);
