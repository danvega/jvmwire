CREATE TABLE source_suggestions (
    id BIGSERIAL PRIMARY KEY,
    name VARCHAR(200) NOT NULL,
    site_url TEXT NOT NULL,
    feed_url TEXT NOT NULL DEFAULT '',
    submitted_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE UNIQUE INDEX suggestion_site ON source_suggestions (rtrim(site_url, '/'));
CREATE UNIQUE INDEX suggestion_feed ON source_suggestions (feed_url) WHERE feed_url <> '';
