package dev.jvmwire.tracker;

import dev.jvmwire.ingest.RssAtomParser;
import dev.jvmwire.ingest.RssAtomParser.ParsedItem;
import dev.jvmwire.ingest.TextSanitizer;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.*;
import java.util.regex.Pattern;
import org.jsoup.Jsoup;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.yaml.snakeyaml.LoaderOptions;
import org.yaml.snakeyaml.Yaml;
import org.yaml.snakeyaml.constructor.SafeConstructor;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/** Independent, replace-on-success snapshots keep upstream failures off the request path. */
@Service
public class TrackerService {
    public interface Entry {
        String keywords();
        List<String> filters();
    }

    private static String normalized(String value) {
        return java.text.Normalizer.normalize(Objects.toString(value, ""), java.text.Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "").strip().toLowerCase(Locale.ROOT);
    }

    public static <T extends Entry> List<T> search(List<T> entries, String query, String filter) {
        String group = normalized(filter);
        String[] words = normalized(query).split("\\s+");
        return entries.stream().filter(entry -> group.isEmpty()
                        || entry.filters().stream().anyMatch(f -> normalized(f).equals(group)))
                .filter(entry -> {
                    String haystack = normalized(entry.keywords());
                    for (String word : words) if (!haystack.contains(word)) return false;
                    return true;
                }).toList();
    }

    public record PackageFix(String artifact, String affected, String fixed) {}
    public record Advisory(String id, String alias, String title, String severity, String date,
                           String source, String url, List<PackageFix> packages, boolean exploited) implements Entry {
        public String keywords() { return String.join(" ", id, alias, title, severity, source, packages.toString()); }
        public List<String> filters() { return List.of(severity, source, exploited ? "Known exploited" : ""); }
        Advisory markExploited() {
            return new Advisory(id, alias, title, severity, date, source, url, packages, true);
        }
    }
    public record Jdk(String line, String version, String kind, boolean lts, String date, String url) implements Entry {
        public String keywords() { return "JDK " + line + " " + version + " " + kind + (lts ? " LTS" : ""); }
        public List<String> filters() {
            return List.of(kind.equals("Early build") ? "Early builds" : "Oracle releases", lts ? "LTS" : "", kind);
        }
    }
    public record Jep(String number, String title, String status, String release, String updated,
                      String url, String change) implements Entry {
        public String keywords() { return "JEP " + number + " " + title + " " + status + " JDK " + release; }
        public List<String> filters() { return List.of(status, change.isEmpty() ? "" : "Changed"); }
    }
    public record Champion(String name, String year, String country, String status, String website, String profile) implements Entry {
        public String keywords() { return String.join(" ", name, year, country, status); }
        public List<String> filters() { return List.of(year, country); }
    }
    public record Discussion(String title, String source, String url, String comments, int points, String date, String author) implements Entry {
        public String platform() { return comments.startsWith("https://dev.to/") ? "DEV" : "Hacker News"; }
        public String keywords() { return String.join(" ", title, source, platform(), author); }
        public List<String> filters() { return List.of(platform()); }
    }
    public record Sync(String name, String status, String lastUpdated) {}

    private final JdbcClient db;
    private final ObjectMapper json;
    private final RssAtomParser feeds;

    public TrackerService(JdbcClient db, ObjectMapper json, RssAtomParser feeds) {
        this.db = db;
        this.json = json;
        this.feeds = feeds;
    }

    private <T> List<T> read(String slug, Class<T> type) {
        return db.sql("SELECT payload FROM tracker_snapshots JOIN sources USING (slug) WHERE slug=:slug AND enabled")
                .param("slug", slug).query(String.class).optional()
                .<List<T>>map(body -> json.readValue(body, json.getTypeFactory().constructCollectionType(List.class, type)))
                .orElse(List.of());
    }

    private void save(String slug, List<?> rows) {
        if (rows.isEmpty()) throw new IllegalArgumentException("No usable records from " + slug);
        db.sql("""
                INSERT INTO tracker_snapshots(slug, payload, item_count) VALUES (:slug, :data, :count)
                ON CONFLICT(slug) DO UPDATE SET payload=excluded.payload, item_count=excluded.item_count, refreshed_at=NOW()
                """).param("slug", slug).param("data", json.writeValueAsString(rows)).param("count", rows.size()).update();
    }

    public List<Sync> status(List<String> slugs) {
        return db.sql("""
                SELECT s.name, s.enabled, s.last_error, s.last_success_at, t.refreshed_at FROM sources s
                LEFT JOIN tracker_snapshots t ON t.slug=s.slug WHERE s.slug IN (:slugs) ORDER BY s.name
                """).param("slugs", slugs).query((r, n) -> {
                    var at = r.getTimestamp("last_success_at");
                    if (at == null) at = r.getTimestamp("refreshed_at");
                    String state = !r.getBoolean("enabled") ? "Paused" : r.getString("last_error") != null
                            ? "Update failed" : at == null ? "Pending" : "Checked";
                    return new Sync(r.getString("name"), state, at == null ? "" : at.toInstant().toString().substring(0,16).replace('T',' ') + " UTC");
                }).list();
    }

    public List<ParsedItem> refresh(String slug, byte[] body) throws Exception {
        switch (slug) {
            case "kotlin-releases" -> { return kotlin(body); }
            case "jep-index" -> save(slug, proposals(body, read(slug, Jep.class)));
            case "java-champions" -> save(slug, members(body));
            case "maven-advisories" -> save(slug, maven(json.readTree(body)));
            case "kev" -> save(slug, json.readTree(body).path("vulnerabilities").valueStream()
                    .map(item -> str(item, "cveID")).filter(id -> id.startsWith("CVE-")).toList());
            case "nvd-java", "nvd-openjdk" -> saveRuntime(slug, json.readTree(body));
            case "openjdk-builds" -> save(slug, builds(feeds.parse(body, 30)));
            case "oracle-jdk-releases" -> {
                var releases = oracle(json.readTree(body));
                save(slug, releases);
                // The full history lives on the tracker. Only recent versions belong in the wire.
                return releases.stream().filter(r -> Instant.parse(r.date()+"T00:00:00Z").isAfter(Instant.now().minusSeconds(86400L * 60)))
                        .map(r -> new ParsedItem("oracle-" + r.version(), r.url(), "Oracle JDK " + r.version() + " released",
                                "Oracle JDK " + r.line() + (r.lts() ? " LTS" : "") + " · " + r.kind() + " · Release notes",
                                "Oracle", null, null, null, Instant.parse(r.date()+"T00:00:00Z"))).toList();
            }
            default -> throw new IllegalArgumentException("Unknown tracker " + slug);
        }
        return List.of();
    }

    private static String str(JsonNode node, String field) {
        return node.path(field).asString("").strip();
    }

    private static String date(String timestamp) {
        return timestamp.length() < 10 ? "" : timestamp.substring(0,10).replace('/', '-');
    }

    private static String safe(String link) {
        return Objects.toString(TextSanitizer.safeHttpUrl(link), "");
    }

    private static final Pattern JVM_STORY = Pattern.compile(
            "\\b(java\\d*|jvm|jdk\\d*|openjdk|hotspot|spring(?:boot)?|kotlin|gradle|maven|scala|micronaut|quarkus|"
            + "jakarta|jpa|hibernate|junit|mockito|loom|leyden|valhalla|graalvm|jep|netty|intellij|baeldung|tomcat|langchain4j|testcontainers)\\b",
            Pattern.CASE_INSENSITIVE);

    public List<ParsedItem> devArticles(byte[] body) {
        JsonNode data = json.readTree(body);
        if (!data.isArray()) throw new IllegalArgumentException("Expected a DEV article list");
        var items = new ArrayList<ParsedItem>();
        for (var article : data) {
            int reactions = article.path("positive_reactions_count").asInt(0);
            int comments = article.path("comments_count").asInt(0);
            if (reactions < 3 && comments < 2) continue;
            String url = safe(str(article, "url"));
            String canonical = safe(str(article, "canonical_url"));
            String title = TextSanitizer.cleanTitle(str(article, "title"));
            String summary = TextSanitizer.cleanSummary(str(article, "description"), 280);
            if (!url.startsWith("https://dev.to/") || title.isBlank()
                    || !JVM_STORY.matcher(title + " " + summary).find()) continue;
            var when = Instant.parse(str(article, "published_at"));
            if (when.isAfter(Instant.now().plusSeconds(3600))) continue;
            items.add(new ParsedItem("dev-" + str(article, "id"), canonical.isEmpty() ? url : canonical,
                    title, summary,
                    TextSanitizer.cleanSummary(str(article.path("user"), "name"), 110), null,
                    reactions, url+"#comments", when));
            if (items.size() == 4) break;
        }
        return items;
    }

    static List<ParsedItem> kotlin(byte[] body) {
        var dates = java.time.format.DateTimeFormatter.ofPattern("MMMM d, uuuu", Locale.ENGLISH);
        var rows = new ArrayList<ParsedItem>();
        for (var cell : Jsoup.parse(new String(body, StandardCharsets.UTF_8)).select("tr td:first-child")) {
            var fields = cell.select("b");
            var link = cell.selectFirst("a[href]");
            if (fields.size() < 2 || link == null) continue;
            String version = fields.first().text();
            String url = "https://github.com/JetBrains/kotlin/releases/tag/v" + version;
            if (!version.matches("\\d+\\.\\d+\\.\\d+") || !url.equals(link.attr("href"))) continue;
            Instant date = java.time.LocalDate.parse(fields.get(1).text(), dates).atStartOfDay(java.time.ZoneOffset.UTC).toInstant();
            rows.add(new ParsedItem("kotlin-" + version, url, "Kotlin " + version + " released",
                    "Release notes and downloads from JetBrains.", "JetBrains", null, null, null, date));
            if (rows.size() == 10) break;
        }
        if (rows.isEmpty()) throw new IllegalArgumentException("No Kotlin versions found");
        return rows;
    }

    static List<Jdk> oracle(JsonNode root) {
        var rows = new ArrayList<Jdk>();
        for (var item : root.path("items")) {
            var jdk = item.path("jdkDetails");
            String version = str(item, "releaseVersion");
            String url = safe(str(item, "releaseNotesUrl"));
            if (version.isBlank() || url.isEmpty() || version.contains("-perf")) continue;
            String kind = switch (str(item, "releaseType")) {
                case "CPU" -> "Critical patch update";
                case "FEATURE" -> "Feature release";
                default -> str(item, "releaseType");
            };
            rows.add(new Jdk(str(jdk, "jdkVersion"), version, kind, jdk.path("isLts").asBoolean(false),
                    date(str(item,"releaseDate")), url));
        }
        return rows;
    }

    static List<Jdk> builds(List<ParsedItem> tags) {
        var rows = new ArrayList<Jdk>();
        var pattern = Pattern.compile("^jdk-(\\d+)\\+(\\d+)$");
        Set<String> seen = new HashSet<>();
        for (var item : tags) {
            var match = pattern.matcher(item.title());
            if (match.matches() && seen.add(match.group(1)))
                rows.add(new Jdk(match.group(1), item.title(), "Early build", false,
                        date(item.publishedAt().toString()), item.url()));
        }
        return rows;
    }

    static List<Jep> proposals(byte[] body, List<Jep> previous) {
        var old = new HashMap<String, Jep>();
        previous.forEach(j -> old.put(j.number(), j));
        var rows = new ArrayList<Jep>();
        for (var row : Jsoup.parse(new String(body, StandardCharsets.UTF_8)).select("tr")) {
            var cells = row.select("td");
            if (cells.size() < 7) continue;
            String id = cells.get(0).text();
            if (!id.matches("[0-9]+")) continue;
            String title = cells.get(1).text().replaceFirst("(?i)^(JEP draft: *)+", "");
            String status = cells.get(3).text().replaceFirst("^Closed\\p{Z}*/\\p{Z}*", "");
            String line = cells.get(6).text();
            Jep prior = old.get(id);
            String change = "";
            if (prior != null) {
                change = prior.change();
                if (!status.equals(prior.status()) || !line.equals(prior.release()))
                    change = "Previously " + prior.status() + (prior.release().isBlank() ? "" : " · JDK " + prior.release());
            } else if (!old.isEmpty()) change = "New proposal";
            rows.add(new Jep(id, title, status, line, date(cells.get(5).text()), "https://openjdk.org/jeps/" + id, change));
        }
        if (rows.size() < 300) throw new IllegalArgumentException("Incomplete proposal index");
        rows.sort(Comparator.comparing(Jep::updated).reversed());
        return rows;
    }

    private static String field(Map<?,?> data, String key) {
        return Objects.toString(data.get(key), "").strip();
    }

    static List<Champion> members(byte[] bytes) {
        var options = new LoaderOptions();
        options.setMaxAliasesForCollections(10);
        Map<?,?> doc = new Yaml(new SafeConstructor(options)).load(new String(bytes, StandardCharsets.UTF_8));
        var rows = new ArrayList<Champion>();
        for (Object entry : (List<?>) doc.get("members")) {
            var member = (Map<?,?>) entry;
            var country = (Map<?,?>) member.get("country");
            Map<?,?> social = member.get("social") instanceof Map<?,?> sites ? sites : Map.of();
            String status = member.get("status") instanceof List<?> flags
                    ? String.join(" · ", flags.stream().map(s -> s.toString().replace('-', ' ')).toList()) : "";
            String profile = "";
            for (String key : List.of("github","bluesky","linkedin","mastodon")) {
                profile = safe(field(social, key));
                if (!profile.isBlank()) break;
            }
            rows.add(new Champion(field(member, "name"), field(member, "year"), field(country, "nomination"),
                    status, safe(field(social, "website")), profile));
        }
        if (rows.size() < 300) throw new IllegalArgumentException("Incomplete members directory");
        rows.sort(Comparator.comparing(Champion::year).reversed().thenComparing(Champion::name));
        return rows;
    }

    static List<Advisory> maven(JsonNode data) {
        var rows = new ArrayList<Advisory>();
        for (var item : data) {
            if (!str(item,"withdrawn_at").isBlank()) continue;
            var fixes = new LinkedHashSet<PackageFix>();
            for (var v : item.path("vulnerabilities")) {
                if (!"maven".equals(str(v.path("package"), "ecosystem"))) continue;
                fixes.add(new PackageFix(str(v.path("package"), "name"), str(v, "vulnerable_version_range"),
                        str(v, "first_patched_version")));
            }
            if (fixes.isEmpty()) continue;
            String cve = str(item,"cve_id"), ghsa = str(item,"ghsa_id");
            rows.add(new Advisory(cve.isEmpty() ? ghsa : cve, cve.isEmpty() ? "" : ghsa,
                    str(item,"summary"), str(item,"severity"), date(str(item,"published_at")),
                    "Maven", safe(str(item,"html_url")), List.copyOf(fixes), false));
        }
        return rows;
    }

    // A valid rolling window can be empty.
    private void saveRuntime(String slug, JsonNode data) {
        if (data.path("totalResults").asInt(-1) == 0 && data.path("vulnerabilities").isArray()) {
            db.sql("DELETE FROM tracker_snapshots WHERE slug=:slug").param("slug", slug).update();
        } else save(slug, runtime(data));
    }

    static List<Advisory> runtime(JsonNode data) {
        var rows = new ArrayList<Advisory>();
        for (var vuln : data.path("vulnerabilities")) {
            var cve = vuln.path("cve");
            if (str(cve,"vulnStatus").equals("Rejected")) continue;
            String id = str(cve, "id");
            String text = cve.path("descriptions").valueStream().filter(d -> str(d,"lang").equals("en"))
                    .map(d -> str(d,"value")).findFirst().orElse("");
            String severity = "unknown";
            for (String key : List.of("cvssMetricV40","cvssMetricV31","cvssMetricV30")) {
                String value = str(cve.path("metrics").path(key).path(0).path("cvssData"), "baseSeverity");
                if (!value.isBlank()) { severity = value.toLowerCase(Locale.ROOT); break; }
            }
            rows.add(new Advisory(id, "", TextSanitizer.cleanSummary(text, 360), severity, date(str(cve,"published")),
                    "Runtime", "https://nvd.nist.gov/vuln/detail/" + id, List.of(), false));
        }
        return rows;
    }

    public void spring(List<ParsedItem> items) {
        // This optional source stays off until an editor explicitly enables it.
        var rows = new ArrayList<Advisory>();
        for (var item : items) {
            var parts = item.title().split(" - ", 3);
            if (parts.length == 3) rows.add(new Advisory(parts[0].toUpperCase(Locale.ROOT), "", parts[2],
                    parts[1].toLowerCase(Locale.ROOT), date(item.publishedAt().toString()), "Spring", item.url(), List.of(), false));
        }
        save("spring-advisories", rows);
    }

    public List<Advisory> security() {
        var kev = new HashSet<>(read("kev", String.class));
        var results = new ArrayList<Advisory>();
        for (String slug : List.of("maven-advisories", "nvd-java", "nvd-openjdk", "spring-advisories")) {
            results.addAll(read(slug, Advisory.class));
        }
        return merge(results, kev);
    }

    static List<Advisory> merge(List<Advisory> results, Set<String> kev) {
        var rows = new LinkedHashMap<String,Advisory>();
        for (var a : results) rows.putIfAbsent(a.id(), kev.contains(a.id()) ? a.markExploited() : a);
        return rows.values().stream().sorted(Comparator.comparing(Advisory::date).reversed()).toList();
    }

    public List<Jep> jeps() { return read("jep-index", Jep.class); }
    public List<Champion> champions() { return read("java-champions", Champion.class); }
    public List<Jdk> jdks() {
        var rows = new ArrayList<>(read("openjdk-builds", Jdk.class));
        rows.addAll(read("oracle-jdk-releases", Jdk.class));
        return rows;
    }

    public record Story(String title, String url) {}

    public List<Story> storiesBy(String name) {
        return db.sql("""
                SELECT a.title, a.url FROM articles a JOIN sources s ON s.id=a.source_id
                WHERE s.enabled AND lower(s.name) = lower(:name)
                ORDER BY a.published_at DESC LIMIT 5
                """).param("name", name).query(Story.class).list();
    }

    public List<Discussion> discussions() {
        return db.sql("""
                SELECT a.title,s.name,a.url,a.comments_url,a.points,a.published_at,COALESCE(a.author, '')
                FROM articles a JOIN sources s ON s.id=a.source_id
                WHERE s.enabled AND (
                    (a.comments_url LIKE 'https://dev.to/%' AND EXISTS (
                        SELECT 1 FROM sources d WHERE d.source_type='DEV' AND d.enabled
                    )) OR (a.comments_url LIKE 'https://news.ycombinator.com/%' AND EXISTS (
                        SELECT 1 FROM sources h WHERE h.source_type='HN_ALGOLIA' AND h.enabled
                    ))
                ) ORDER BY a.published_at DESC LIMIT 120
                """).query((rs,n) -> new Discussion(rs.getString(1),rs.getString(2),rs.getString(3),
                        rs.getString(4),rs.getInt(5),date(rs.getTimestamp(6).toInstant().toString()),rs.getString(7))).list();
    }
}
