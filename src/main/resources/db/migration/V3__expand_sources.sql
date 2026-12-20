-- Spring advisories are opt-in because the feed can publish large batches.
INSERT INTO sources
    (slug, name, url, site_url, source_type, primary_topic, trust_weight, fetch_interval_minutes, enabled)
VALUES
    ('spring-advisories', 'Spring Security Advisories', 'https://spring.io/security.atom', 'https://spring.io/security/', 'RSS_ATOM', 'SECURITY', 22, 15, false),
    ('mcp-blog', 'MCP Blog', 'https://blog.modelcontextprotocol.io/index.xml', 'https://blog.modelcontextprotocol.io/', 'RSS_ATOM', 'MCP', 18, 30, true),
    ('hibernate-blog', 'Hibernate Blog', 'https://in.relation.to/blog.atom', 'https://in.relation.to/', 'RSS_ATOM', 'JAVA', 16, 30, true),
    ('gradle-blog', 'Gradle Blog', 'https://feed.gradle.org/blog.atom', 'https://blog.gradle.org/', 'RSS_ATOM', 'JAVA', 17, 30, true),
    ('micronaut-blog', 'Micronaut Blog', 'https://micronaut.io/rss.xml', 'https://micronaut.io/blog/', 'RSS_ATOM', 'JAVA', 15, 30, true),
    ('gunnar-morling', 'Gunnar Morling', 'https://www.morling.dev/index.xml', 'https://www.morling.dev/', 'RSS_ATOM', 'JAVA', 16, 60, true),
    ('kotlin-blog', 'Kotlin Blog', 'https://blog.jetbrains.com/kotlin/feed/', 'https://blog.jetbrains.com/kotlin/', 'RSS_ATOM', 'JAVA', 14, 60, true),
    ('spring-modulith-releases', 'Spring Modulith Releases', 'https://github.com/spring-projects/spring-modulith/releases.atom', 'https://github.com/spring-projects/spring-modulith/releases', 'GITHUB_RELEASE', 'RELEASE', 20, 30, true)
ON CONFLICT (slug) DO NOTHING;
