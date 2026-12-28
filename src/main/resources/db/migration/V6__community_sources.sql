-- Keep any feeds already added or edited through the admin UI.
INSERT INTO sources (slug, name, url, site_url, source_type, primary_topic, trust_weight, fetch_interval_minutes)
SELECT seed.* FROM (VALUES
    ('ankurm-blog', 'Ankur''s Blog', 'https://ankurm.com/feed/', 'https://ankurm.com/', 'RSS_ATOM', 'JAVA', 14, 60),
    ('embabel-agent-releases', 'Embabel Agent Releases', 'https://github.com/embabel/embabel-agent/releases.atom', 'https://github.com/embabel/embabel-agent/releases', 'GITHUB_RELEASE', 'RELEASE', 20, 30),
    ('google-adk-java-releases', 'Google ADK for Java Releases', 'https://github.com/google/adk-java/releases.atom', 'https://github.com/google/adk-java/releases', 'GITHUB_RELEASE', 'RELEASE', 20, 30),
    ('a2a-java-releases', 'A2A Java SDK Releases', 'https://github.com/a2aproject/a2a-java/releases.atom', 'https://github.com/a2aproject/a2a-java/releases', 'GITHUB_RELEASE', 'RELEASE', 18, 30),
    ('mcp-toolbox-sdk-java-releases', 'MCP Toolbox SDK for Java Releases', 'https://github.com/googleapis/mcp-toolbox-sdk-java/releases.atom', 'https://github.com/googleapis/mcp-toolbox-sdk-java/releases', 'GITHUB_RELEASE', 'MCP', 18, 30),
    ('jitllm-releases', 'jitLLM Releases', 'https://github.com/beehive-lab/jitllm/releases.atom', 'https://github.com/beehive-lab/jitllm/releases', 'GITHUB_RELEASE', 'RELEASE', 18, 30)
) AS seed(slug, name, url, site_url, source_type, primary_topic, trust_weight, fetch_interval_minutes)
WHERE NOT EXISTS (SELECT 1 FROM sources s WHERE s.url = seed.url)
ON CONFLICT (slug) DO NOTHING;
