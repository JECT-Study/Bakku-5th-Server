CREATE INDEX idx_post_author_status ON post (author_id, status, id DESC);

DROP INDEX idx_post_author_id;
