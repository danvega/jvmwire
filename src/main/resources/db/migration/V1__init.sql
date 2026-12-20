CREATE TABLE sources (
    id BIGSERIAL PRIMARY KEY,
    slug VARCHAR(100) NOT NULL UNIQUE,
    name VARCHAR(200) NOT NULL,
    url TEXT NOT NULL,
    site_url TEXT NOT NULL,
    source_type VARCHAR(40) NOT NULL,
    primary_topic VARCHAR(40) NOT NULL,
    trust_weight INTEGER NOT NULL DEFAULT 10,
    fetch_interval_minutes INTEGER NOT NULL DEFAULT 15,
    enabled BOOLEAN NOT NULL DEFAULT TRUE,
    etag TEXT,
    last_modified TEXT,
    last_fetched_at TIMESTAMPTZ,
    last_success_at TIMESTAMPTZ,
    last_error TEXT,
    consecutive_failures INTEGER NOT NULL DEFAULT 0,
    last_latency_ms INTEGER,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE story_clusters (
    id BIGSERIAL PRIMARY KEY,
    title TEXT NOT NULL,
    primary_topic VARCHAR(40) NOT NULL,
    article_count INTEGER NOT NULL DEFAULT 1,
    importance_score DOUBLE PRECISION NOT NULL DEFAULT 0,
    first_published_at TIMESTAMPTZ NOT NULL,
    last_published_at TIMESTAMPTZ NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE articles (
    id BIGSERIAL PRIMARY KEY,
    source_id BIGINT NOT NULL REFERENCES sources(id) ON DELETE CASCADE,
    cluster_id BIGINT REFERENCES story_clusters(id) ON DELETE SET NULL,
    external_id TEXT,
    canonical_url TEXT NOT NULL UNIQUE,
    url TEXT NOT NULL,
    title TEXT NOT NULL,
    summary TEXT NOT NULL DEFAULT '',
    author VARCHAR(255),
    image_url TEXT,
    primary_topic VARCHAR(40) NOT NULL,
    topics TEXT[] NOT NULL DEFAULT '{}',
    release_project VARCHAR(100),
    release_version VARCHAR(100),
    is_release BOOLEAN NOT NULL DEFAULT FALSE,
    points INTEGER,
    comments_url TEXT,
    importance_score DOUBLE PRECISION NOT NULL DEFAULT 0,
    published_at TIMESTAMPTZ NOT NULL,
    fetched_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    search_vector tsvector GENERATED ALWAYS AS (
        setweight(to_tsvector('english', coalesce(title, '')), 'A') ||
        setweight(to_tsvector('english', coalesce(summary, '')), 'B') ||
        setweight(to_tsvector('english', coalesce(release_project, '')), 'A') ||
        setweight(to_tsvector('english', coalesce(release_version, '')), 'A')
    ) STORED
);

CREATE TABLE ingest_runs (
    id BIGSERIAL PRIMARY KEY,
    source_id BIGINT NOT NULL REFERENCES sources(id) ON DELETE CASCADE,
    started_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    finished_at TIMESTAMPTZ,
    status VARCHAR(30) NOT NULL,
    http_status INTEGER,
    items_seen INTEGER NOT NULL DEFAULT 0,
    items_inserted INTEGER NOT NULL DEFAULT 0,
    latency_ms INTEGER,
    error_message TEXT
);

CREATE INDEX idx_articles_published_at ON articles (published_at DESC, id DESC);
CREATE INDEX idx_articles_primary_topic ON articles (primary_topic, published_at DESC);
CREATE INDEX idx_articles_is_release ON articles (is_release, published_at DESC) WHERE is_release = TRUE;
CREATE INDEX idx_articles_cluster_id ON articles (cluster_id) WHERE cluster_id IS NOT NULL;
CREATE INDEX idx_articles_topics ON articles USING GIN (topics);
CREATE INDEX idx_articles_search_vector ON articles USING GIN (search_vector);
CREATE INDEX idx_story_clusters_last_pub ON story_clusters (last_published_at DESC, importance_score DESC);
CREATE INDEX idx_ingest_runs_source_started ON ingest_runs (source_id, started_at DESC);
