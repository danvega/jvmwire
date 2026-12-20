package dev.jvmwire.ingest;

import dev.jvmwire.domain.Source;
import dev.jvmwire.domain.SourceType;
import dev.jvmwire.domain.Topic;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.springframework.stereotype.Component;

@Component
public class ArticleClassifier {

    private static final Pattern VERSION_PATTERN = Pattern.compile(
            "\\b(v?\\d+\\.\\d+(?:\\.\\d+){0,3}(?:[-.](?:M|RC|CR|ALPHA|BETA|SNAPSHOT|FINAL)\\d*)?)\\b",
            Pattern.CASE_INSENSITIVE
    );

    private static final Pattern JAVA_KEYWORDS = Pattern.compile(
            "\\b(java|jdk|openjdk|jvm|jep|graalvm|virtual thread|loom|valhalla|leyden|panama|amber|quarkus|micronaut|hibernate|jakarta|maven|gradle|kotlin|intellij|netbeans|eclipse|jfr|gc|zgc|shenandoah)\\b",
            Pattern.CASE_INSENSITIVE
    );

    private static final Pattern SPRING_KEYWORDS = Pattern.compile(
            "\\b(spring|spring boot|spring ai|spring framework|spring security|spring data|spring cloud|spring batch|spring modulith|spring grpc|this week in spring|initializr)\\b",
            Pattern.CASE_INSENSITIVE
    );

    private static final Pattern AI_KEYWORDS = Pattern.compile(
            "\\b(ai|llm|agent|agents|agentic|rag|embedding|vector|openai|anthropic|claude|gemini|gpt|llama|mistral|deepseek|langchain|langchain4j|hugging face|mcp|model context protocol|reasoning|inference|transformer|prompt|token)\\b",
            Pattern.CASE_INSENSITIVE
    );

    private static final Pattern MCP_KEYWORDS = Pattern.compile(
            "\\b(mcp|model context protocol|streamable http|mcp server|mcp client|java-sdk)\\b",
            Pattern.CASE_INSENSITIVE
    );

    private static final Pattern SECURITY_KEYWORDS = Pattern.compile(
            "\\b(cve-|vulnerability|security|zero-day|patch|advisory|oauth|oidc|jwt|passkey|supply chain|exploit)\\b",
            Pattern.CASE_INSENSITIVE
    );

    private static final Pattern RELEASE_KEYWORDS = Pattern.compile(
            "\\b(released|release|available now|announcing|ga\\b|milestone|release candidate|\\brc\\d+\\b|\\bm\\d+\\b|now available)\\b",
            Pattern.CASE_INSENSITIVE
    );

    public record Classification(
            Topic primaryTopic,
            List<String> topics,
            boolean release,
            String releaseProject,
            String releaseVersion,
            double importanceScore
    ) {}

    public Classification classify(Source source, String title, String summary, Integer points) {
        String haystack = ((title == null ? "" : title) + " " + (summary == null ? "" : summary)).toLowerCase(Locale.ROOT);
        Set<String> tags = new LinkedHashSet<>();

        boolean hasSpring = SPRING_KEYWORDS.matcher(haystack).find() || source.primaryTopic() == Topic.SPRING;
        boolean hasJava = JAVA_KEYWORDS.matcher(haystack).find() || source.primaryTopic() == Topic.JAVA;
        boolean hasAi = AI_KEYWORDS.matcher(haystack).find() || source.primaryTopic() == Topic.AI;
        boolean hasMcp = MCP_KEYWORDS.matcher(haystack).find() || source.primaryTopic() == Topic.MCP;
        boolean hasSecurity = SECURITY_KEYWORDS.matcher(haystack).find();

        boolean oracle = source.slug().equals("oracle-jdk-releases") && title != null && title.startsWith("Oracle JDK ");
        String version = oracle ? title.substring("Oracle JDK ".length()).split(" ")[0] : extractVersion(title);
        boolean isRelease = oracle || source.sourceType() == SourceType.GITHUB_RELEASE
                || (RELEASE_KEYWORDS.matcher(title == null ? "" : title).find() && version != null);
        String releaseProject = isRelease ? inferReleaseProject(source, title) : null;

        if (hasSpring) tags.add(Topic.SPRING.slug());
        if (hasJava) tags.add(Topic.JAVA.slug());
        if (hasAi) tags.add(Topic.AI.slug());
        if (hasMcp) {
            tags.add(Topic.MCP.slug());
            tags.add(Topic.AI.slug());
        }
        if (hasSecurity) tags.add(Topic.SECURITY.slug());
        if (isRelease) tags.add(Topic.RELEASE.slug());

        if (tags.isEmpty()) {
            tags.add(source.primaryTopic().slug());
        }

        Topic primary = pickPrimary(source, hasSpring, hasMcp, hasAi, hasJava, hasSecurity, isRelease, title);

        double score = source.trustWeight();
        if (isRelease) score += 16.0;
        if (hasSpring && hasAi) score += 12.0; // The exact sweet spot of JVM Wire!
        if (hasMcp) score += 10.0;
        if (hasSecurity) score += 9.0;
        if (title != null && title.toLowerCase(Locale.ROOT).contains("this week in spring")) score += 14.0;
        if (title != null && title.toLowerCase(Locale.ROOT).contains("jep ")) score += 12.0;
        if (points != null && points > 0) {
            score += Math.min(25.0, Math.log10(points + 1) * 10.0);
        }
        if (version != null && !version.toUpperCase(Locale.ROOT).contains("SNAPSHOT")) {
            score += 4.0;
        }

        return new Classification(
                primary,
                List.copyOf(tags),
                isRelease,
                releaseProject,
                isRelease ? normalizeVersion(version) : null,
                Math.round(score * 10.0) / 10.0
        );
    }

    private Topic pickPrimary(
            Source source,
            boolean hasSpring,
            boolean hasMcp,
            boolean hasAi,
            boolean hasJava,
            boolean hasSecurity,
            boolean isRelease,
            String title
    ) {
        String lowerTitle = title == null ? "" : title.toLowerCase(Locale.ROOT);
        if (isRelease && (source.sourceType() == SourceType.GITHUB_RELEASE || source.primaryTopic() == Topic.RELEASE)) {
            return Topic.RELEASE;
        }
        if (hasSecurity && lowerTitle.contains("cve")) {
            return Topic.SECURITY;
        }
        if (hasMcp && lowerTitle.contains("mcp")) {
            return Topic.MCP;
        }
        if (hasSpring && (lowerTitle.contains("spring") || source.primaryTopic() == Topic.SPRING)) {
            return Topic.SPRING;
        }
        if (hasAi && (source.primaryTopic() == Topic.AI || lowerTitle.contains("ai") || lowerTitle.contains("llm") || lowerTitle.contains("agent") || lowerTitle.contains("claude") || lowerTitle.contains("gemini") || lowerTitle.contains("openai"))) {
            return Topic.AI;
        }
        if (hasJava) {
            return Topic.JAVA;
        }
        if (hasSpring) {
            return Topic.SPRING;
        }
        if (hasAi) {
            return Topic.AI;
        }
        return source.primaryTopic() == Topic.RELEASE ? Topic.JAVA : source.primaryTopic();
    }

    private String extractVersion(String title) {
        if (title == null) {
            return null;
        }
        Matcher m = VERSION_PATTERN.matcher(title);
        if (m.find()) {
            return m.group(1);
        }
        return null;
    }

    private String normalizeVersion(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        return raw.startsWith("v") || raw.startsWith("V") ? raw.substring(1) : raw;
    }

    private String inferReleaseProject(Source source, String title) {
        String slug = source.slug();
        if ("spring-boot-releases".equals(slug)) return "Spring Boot";
        if ("spring-framework-releases".equals(slug)) return "Spring Framework";
        if ("spring-ai-releases".equals(slug)) return "Spring AI";
        if ("langchain4j-releases".equals(slug)) return "LangChain4j";
        if ("mcp-java-sdk-releases".equals(slug)) return "MCP Java SDK";
        if ("mcp-spec-releases".equals(slug)) return "MCP Specification";
        if (slug.equals("kotlin-releases")) return "Kotlin";
        if (slug.equals("oracle-jdk-releases")) return "Oracle JDK";
        if (source.sourceType() == SourceType.GITHUB_RELEASE) return source.name().replace(" Releases", "");
        if (title == null) {
            return source.name();
        }
        String lower = title.toLowerCase(Locale.ROOT);
        if (lower.contains("spring boot")) return "Spring Boot";
        if (lower.contains("spring ai")) return "Spring AI";
        if (lower.contains("spring framework")) return "Spring Framework";
        if (lower.contains("spring security")) return "Spring Security";
        if (lower.contains("spring data")) return "Spring Data";
        if (lower.contains("spring cloud")) return "Spring Cloud";
        if (lower.contains("quarkus")) return "Quarkus";
        if (lower.contains("micronaut")) return "Micronaut";
        if (lower.contains("langchain4j")) return "LangChain4j";
        if (lower.contains("openjdk") || lower.contains("jdk ")) return "OpenJDK";
        if (lower.contains("intellij")) return "IntelliJ IDEA";
        return source.name().replace(" Releases", "");
    }
}
