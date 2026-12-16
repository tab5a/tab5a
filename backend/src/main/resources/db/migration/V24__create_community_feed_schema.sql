CREATE TABLE posts (
                       id BIGINT AUTO_INCREMENT PRIMARY KEY,
                       author_id BIGINT NOT NULL,
                       category VARCHAR(32) NOT NULL,
                       caption VARCHAR(1000) NULL,
                       is_public BOOLEAN NOT NULL DEFAULT TRUE,
                       prep_time_badge VARCHAR(64) NULL,
                       kitchen_id BIGINT NULL,
                       is_recommended BOOLEAN NULL,
                       likes_count INT NOT NULL DEFAULT 0,
                       comments_count INT NOT NULL DEFAULT 0,
                       created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
                       updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
                       deleted_at TIMESTAMP NULL,
                       CONSTRAINT fk_posts_author FOREIGN KEY (author_id) REFERENCES users(id) ON DELETE CASCADE,
                       CONSTRAINT fk_posts_kitchen FOREIGN KEY (kitchen_id) REFERENCES kitchens(id) ON DELETE SET NULL,
                       CONSTRAINT chk_posts_category CHECK (category IN ('RECIPES', 'KITCHEN_HACKS', 'REVIEWS', 'QA', 'HEALTHY'))
);

CREATE INDEX idx_posts_category_created ON posts (category, created_at);
CREATE INDEX idx_posts_author_created ON posts (author_id, created_at);
CREATE INDEX idx_posts_public_created ON posts (is_public, created_at);

CREATE TABLE post_images (
                             id BIGINT AUTO_INCREMENT PRIMARY KEY,
                             post_id BIGINT NOT NULL,
                             image_key VARCHAR(512) NOT NULL,
                             thumbnail_key VARCHAR(512) NULL,
                             display_order INT NOT NULL DEFAULT 0,
                             created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
                             CONSTRAINT fk_post_images_post FOREIGN KEY (post_id) REFERENCES posts(id) ON DELETE CASCADE
);

CREATE INDEX idx_post_images_post_order ON post_images (post_id, display_order);

CREATE TABLE post_mentions (
                               id BIGINT AUTO_INCREMENT PRIMARY KEY,
                               post_id BIGINT NOT NULL,
                               mentioned_user_id BIGINT NULL,
                               mentioned_kitchen_id BIGINT NULL,
                               created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
                               CONSTRAINT fk_post_mentions_post FOREIGN KEY (post_id) REFERENCES posts(id) ON DELETE CASCADE,
                               CONSTRAINT fk_post_mentions_user FOREIGN KEY (mentioned_user_id) REFERENCES users(id) ON DELETE CASCADE,
                               CONSTRAINT fk_post_mentions_kitchen FOREIGN KEY (mentioned_kitchen_id) REFERENCES kitchens(id) ON DELETE CASCADE,
                               CONSTRAINT chk_post_mentions_target CHECK (
                                   (mentioned_user_id IS NOT NULL AND mentioned_kitchen_id IS NULL) OR
                                   (mentioned_user_id IS NULL AND mentioned_kitchen_id IS NOT NULL)
                                   )
);

CREATE INDEX idx_post_mentions_post ON post_mentions (post_id);
CREATE INDEX idx_post_mentions_user ON post_mentions (mentioned_user_id);
CREATE INDEX idx_post_mentions_kitchen ON post_mentions (mentioned_kitchen_id);

CREATE TABLE post_likes (
                            id BIGINT AUTO_INCREMENT PRIMARY KEY,
                            user_id BIGINT NOT NULL,
                            post_id BIGINT NOT NULL,
                            created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
                            CONSTRAINT fk_post_likes_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
                            CONSTRAINT fk_post_likes_post FOREIGN KEY (post_id) REFERENCES posts(id) ON DELETE CASCADE,
                            CONSTRAINT uq_post_likes_user_post UNIQUE (user_id, post_id)
);

CREATE TABLE post_bookmarks (
                                id BIGINT AUTO_INCREMENT PRIMARY KEY,
                                user_id BIGINT NOT NULL,
                                post_id BIGINT NOT NULL,
                                created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
                                CONSTRAINT fk_post_bookmarks_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
                                CONSTRAINT fk_post_bookmarks_post FOREIGN KEY (post_id) REFERENCES posts(id) ON DELETE CASCADE,
                                CONSTRAINT uq_post_bookmarks_user_post UNIQUE (user_id, post_id)
);

CREATE TABLE post_comments (
                               id BIGINT AUTO_INCREMENT PRIMARY KEY,
                               post_id BIGINT NOT NULL,
                               author_id BIGINT NOT NULL,
                               content VARCHAR(1000) NOT NULL,
                               created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
                               deleted_at TIMESTAMP NULL,
                               CONSTRAINT fk_post_comments_post FOREIGN KEY (post_id) REFERENCES posts(id) ON DELETE CASCADE,
                               CONSTRAINT fk_post_comments_author FOREIGN KEY (author_id) REFERENCES users(id) ON DELETE CASCADE
);

CREATE INDEX idx_post_comments_post_created ON post_comments (post_id, created_at);

CREATE TABLE user_follows (
                              id BIGINT AUTO_INCREMENT PRIMARY KEY,
                              follower_id BIGINT NOT NULL,
                              following_id BIGINT NOT NULL,
                              status VARCHAR(20) NOT NULL,
                              created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
                              updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
                              CONSTRAINT fk_user_follows_follower FOREIGN KEY (follower_id) REFERENCES users(id) ON DELETE CASCADE,
                              CONSTRAINT fk_user_follows_following FOREIGN KEY (following_id) REFERENCES users(id) ON DELETE CASCADE,
                              CONSTRAINT uq_user_follows_pair UNIQUE (follower_id, following_id),
                              CONSTRAINT chk_user_follows_status CHECK (status IN ('ACCEPTED', 'PENDING', 'REJECTED')),
                              CONSTRAINT chk_user_follows_not_self CHECK (follower_id <> following_id)
);

CREATE INDEX idx_user_follows_follower_status ON user_follows (follower_id, status);
CREATE INDEX idx_user_follows_following_status ON user_follows (following_id, status);
