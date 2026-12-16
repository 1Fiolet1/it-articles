CREATE TABLE article_tag_snapshots (
    article_id BIGINT PRIMARY KEY,
    article_version BIGINT NOT NULL
);

CREATE TABLE article_tag_usage (
    article_id BIGINT NOT NULL REFERENCES article_tag_snapshots(article_id),
    tag_id BIGINT NOT NULL REFERENCES tags(id),
    PRIMARY KEY (article_id, tag_id)
);

CREATE INDEX idx_article_tag_usage_tag_id ON article_tag_usage(tag_id);
