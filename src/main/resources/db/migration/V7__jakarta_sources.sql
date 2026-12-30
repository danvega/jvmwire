-- Keep any feeds already added or edited through the admin UI.
INSERT INTO sources (slug, name, url, site_url, source_type, primary_topic, trust_weight, fetch_interval_minutes)
SELECT seed.* FROM (VALUES
    ('jakarta-agentic-ai-releases', 'Jakarta Agentic AI Releases', 'https://github.com/jakartaee/agentic-ai/releases.atom', 'https://github.com/jakartaee/agentic-ai/releases', 'GITHUB_RELEASE', 'RELEASE', 20, 30),
    ('hashtag-jakarta-ee', 'Hashtag Jakarta EE', 'https://www.agilejava.eu/feed/', 'https://www.agilejava.eu/', 'RSS_ATOM', 'JAVA', 14, 60),
    ('wildfly-news', 'WildFly News', 'https://www.wildfly.org/feed.xml', 'https://www.wildfly.org/news/', 'RSS_ATOM', 'JAVA', 15, 60),
    ('open-liberty-blog', 'Open Liberty Blog', 'https://openliberty.io/feed.xml', 'https://openliberty.io/blog/', 'RSS_ATOM', 'JAVA', 15, 60)
) AS seed(slug, name, url, site_url, source_type, primary_topic, trust_weight, fetch_interval_minutes)
WHERE NOT EXISTS (SELECT 1 FROM sources s WHERE s.url = seed.url)
ON CONFLICT (slug) DO NOTHING;
