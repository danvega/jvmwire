INSERT INTO sources (slug, name, url, site_url, source_type, primary_topic, trust_weight, fetch_interval_minutes) VALUES
-- Spring ecosystem
('spring-blog', 'Spring Blog', 'https://spring.io/blog.atom', 'https://spring.io/blog', 'RSS_ATOM', 'SPRING', 25, 10),
('spring-boot-releases', 'Spring Boot Releases', 'https://github.com/spring-projects/spring-boot/releases.atom', 'https://github.com/spring-projects/spring-boot/releases', 'GITHUB_RELEASE', 'RELEASE', 28, 15),
('spring-framework-releases', 'Spring Framework Releases', 'https://github.com/spring-projects/spring-framework/releases.atom', 'https://github.com/spring-projects/spring-framework/releases', 'GITHUB_RELEASE', 'RELEASE', 26, 20),
('spring-ai-releases', 'Spring AI Releases', 'https://github.com/spring-projects/spring-ai/releases.atom', 'https://github.com/spring-projects/spring-ai/releases', 'GITHUB_RELEASE', 'RELEASE', 28, 15),
('baeldung-spring', 'Baeldung Spring', 'https://www.baeldung.com/category/spring/feed/', 'https://www.baeldung.com/category/spring', 'RSS_ATOM', 'SPRING', 14, 30),

-- Java & JVM ecosystem
('inside-java', 'Inside Java', 'https://inside.java/feed.xml', 'https://inside.java', 'RSS_ATOM', 'JAVA', 26, 15),
('foojay', 'Foojay.io', 'https://foojay.io/index.xml', 'https://foojay.io', 'RSS_ATOM', 'JAVA', 18, 20),
('infoq-java', 'InfoQ Java', 'https://feed.infoq.com/java/', 'https://www.infoq.com/java/', 'RSS_ATOM', 'JAVA', 22, 15),
('jetbrains-idea', 'IntelliJ IDEA Blog', 'https://blog.jetbrains.com/idea/feed/', 'https://blog.jetbrains.com/idea/', 'RSS_ATOM', 'JAVA', 18, 30),
('quarkus-blog', 'Quarkus Blog', 'https://quarkus.io/feed.xml', 'https://quarkus.io/blog/', 'RSS_ATOM', 'JAVA', 16, 30),
('javacodegeeks', 'Java Code Geeks', 'https://www.javacodegeeks.com/feed', 'https://www.javacodegeeks.com', 'RSS_ATOM', 'JAVA', 8, 45),
('hn-jvm-wire', 'Hacker News (Java / Spring / AI)', 'https://hn.algolia.com/api/v1/search_by_date', 'https://news.ycombinator.com', 'HN_ALGOLIA', 'JAVA', 15, 10),

-- AI, Agents & MCP ecosystem
('langchain4j-releases', 'LangChain4j Releases', 'https://github.com/langchain4j/langchain4j/releases.atom', 'https://github.com/langchain4j/langchain4j/releases', 'GITHUB_RELEASE', 'RELEASE', 22, 20),
('mcp-java-sdk-releases', 'MCP Java SDK Releases', 'https://github.com/modelcontextprotocol/java-sdk/releases.atom', 'https://github.com/modelcontextprotocol/java-sdk/releases', 'GITHUB_RELEASE', 'MCP', 26, 20),
('mcp-spec-releases', 'MCP Spec Releases', 'https://github.com/modelcontextprotocol/modelcontextprotocol/releases.atom', 'https://github.com/modelcontextprotocol/modelcontextprotocol/releases', 'GITHUB_RELEASE', 'MCP', 24, 30),
('openai-news', 'OpenAI News', 'https://openai.com/news/rss.xml', 'https://openai.com/news/', 'RSS_ATOM', 'AI', 22, 20),
('google-research', 'Google Research Blog', 'https://research.google/blog/rss/', 'https://research.google/blog/', 'RSS_ATOM', 'AI', 20, 30),
('simon-willison', 'Simon Willison', 'https://simonwillison.net/atom/everything/', 'https://simonwillison.net/', 'RSS_ATOM', 'AI', 22, 15),
('huggingface-blog', 'Hugging Face Blog', 'https://huggingface.co/blog/feed.xml', 'https://huggingface.co/blog', 'RSS_ATOM', 'AI', 18, 30),
('spring-dev-youtube', 'SpringDeveloper (YouTube)', 'https://www.youtube.com/feeds/videos.xml?channel_id=UC7yfnfvEUlXUIfm8rGLwZdA', 'https://www.youtube.com/@SpringSourceDev', 'YOUTUBE_ATOM', 'SPRING', 20, 30),
('java-youtube', 'Java (YouTube)', 'https://www.youtube.com/feeds/videos.xml?channel_id=UCmRtPmgnQ04CMUpSUqPfhxQ', 'https://www.youtube.com/@java', 'YOUTUBE_ATOM', 'JAVA', 20, 30);
