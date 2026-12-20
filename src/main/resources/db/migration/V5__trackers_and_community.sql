-- Preserve editorial changes, including the existing Spring advisory switch.
CREATE TABLE tracker_snapshots (
    slug VARCHAR(100) PRIMARY KEY REFERENCES sources(slug) ON DELETE CASCADE,
    payload TEXT NOT NULL,
    item_count INTEGER NOT NULL,
    refreshed_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

INSERT INTO sources (slug, name, url, site_url, source_type, primary_topic, trust_weight, fetch_interval_minutes)
SELECT seed.* FROM (VALUES
    ('spring-cloud-releases', 'Spring Cloud Releases', 'https://github.com/spring-cloud/spring-cloud-release/releases.atom', 'https://github.com/spring-cloud/spring-cloud-release/releases', 'GITHUB_RELEASE', 'RELEASE', 23, 30),
    ('spring-data-releases', 'Spring Data Releases', 'https://github.com/spring-projects/spring-data-bom/releases.atom', 'https://github.com/spring-projects/spring-data-bom/releases', 'GITHUB_RELEASE', 'RELEASE', 23, 30),
    ('spring-security-releases', 'Spring Security Releases', 'https://github.com/spring-projects/spring-security/releases.atom', 'https://github.com/spring-projects/spring-security/releases', 'GITHUB_RELEASE', 'RELEASE', 24, 30),
    ('spring-batch-releases', 'Spring Batch Releases', 'https://github.com/spring-projects/spring-batch/releases.atom', 'https://github.com/spring-projects/spring-batch/releases', 'GITHUB_RELEASE', 'RELEASE', 20, 30),
    ('spring-kafka-releases', 'Spring Kafka Releases', 'https://github.com/spring-projects/spring-kafka/releases.atom', 'https://github.com/spring-projects/spring-kafka/releases', 'GITHUB_RELEASE', 'RELEASE', 20, 30),
    ('spring-integration-releases', 'Spring Integration Releases', 'https://github.com/spring-projects/spring-integration/releases.atom', 'https://github.com/spring-projects/spring-integration/releases', 'GITHUB_RELEASE', 'RELEASE', 19, 30),
    ('spring-graphql-releases', 'Spring GraphQL Releases', 'https://github.com/spring-projects/spring-graphql/releases.atom', 'https://github.com/spring-projects/spring-graphql/releases', 'GITHUB_RELEASE', 'RELEASE', 19, 30),
    ('reactor-core-releases', 'Reactor Core Releases', 'https://github.com/reactor/reactor-core/releases.atom', 'https://github.com/reactor/reactor-core/releases', 'GITHUB_RELEASE', 'RELEASE', 21, 30),
    ('micrometer-releases', 'Micrometer Releases', 'https://github.com/micrometer-metrics/micrometer/releases.atom', 'https://github.com/micrometer-metrics/micrometer/releases', 'GITHUB_RELEASE', 'RELEASE', 20, 30),
    ('apache-tomcat-releases', 'Apache Tomcat Releases', 'https://github.com/apache/tomcat/releases.atom', 'https://github.com/apache/tomcat/releases', 'GITHUB_RELEASE', 'RELEASE', 21, 30),
    ('quarkus-releases', 'Quarkus Releases', 'https://github.com/quarkusio/quarkus/releases.atom', 'https://github.com/quarkusio/quarkus/releases', 'GITHUB_RELEASE', 'RELEASE', 22, 30),
    ('micronaut-core-releases', 'Micronaut Core Releases', 'https://github.com/micronaut-projects/micronaut-core/releases.atom', 'https://github.com/micronaut-projects/micronaut-core/releases', 'GITHUB_RELEASE', 'RELEASE', 20, 30),
    ('gradle-releases', 'Gradle Releases', 'https://github.com/gradle/gradle/releases.atom', 'https://github.com/gradle/gradle/releases', 'GITHUB_RELEASE', 'RELEASE', 22, 30),
    ('netty-releases', 'Netty Releases', 'https://github.com/netty/netty/releases.atom', 'https://github.com/netty/netty/releases', 'GITHUB_RELEASE', 'RELEASE', 20, 30),
    ('jackson-databind-releases', 'Jackson Databind Releases', 'https://github.com/FasterXML/jackson-databind/releases.atom', 'https://github.com/FasterXML/jackson-databind/releases', 'GITHUB_RELEASE', 'RELEASE', 20, 30),
    ('mockito-releases', 'Mockito Releases', 'https://github.com/mockito/mockito/releases.atom', 'https://github.com/mockito/mockito/releases', 'GITHUB_RELEASE', 'RELEASE', 18, 30),
    ('vert-x-releases', 'Vert.x Releases', 'https://github.com/eclipse-vertx/vert.x/releases.atom', 'https://github.com/eclipse-vertx/vert.x/releases', 'GITHUB_RELEASE', 'RELEASE', 18, 30),
    ('spring-grpc-releases', 'Spring gRPC Releases', 'https://github.com/spring-projects/spring-grpc/releases.atom', 'https://github.com/spring-projects/spring-grpc/releases', 'GITHUB_RELEASE', 'RELEASE', 18, 30),
    ('spring-amqp-releases', 'Spring AMQP Releases', 'https://github.com/spring-projects/spring-amqp/releases.atom', 'https://github.com/spring-projects/spring-amqp/releases', 'GITHUB_RELEASE', 'RELEASE', 18, 30),
    ('scala-3-releases', 'Scala 3 Releases', 'https://github.com/scala/scala3/releases.atom', 'https://github.com/scala/scala3/releases', 'GITHUB_RELEASE', 'RELEASE', 17, 30),
    ('hibernate-orm-releases', 'Hibernate ORM Releases', 'https://github.com/hibernate/hibernate-orm/releases.atom', 'https://github.com/hibernate/hibernate-orm/releases', 'GITHUB_RELEASE', 'RELEASE', 18, 30),
    ('kotlin-releases', 'Kotlin Releases', 'https://kotlinlang.org/docs/releases.html', 'https://kotlinlang.org/', 'TRACKER', 'RELEASE', 18, 360),
    ('dev-java', 'DEV #java', 'https://dev.to/api/articles?tag=java&top=7&per_page=20', 'https://dev.to/t/java', 'DEV', 'JAVA', 9, 60),
    ('dev-springboot', 'DEV #springboot', 'https://dev.to/api/articles?tag=springboot&top=7&per_page=20', 'https://dev.to/t/springboot', 'DEV', 'SPRING', 9, 60),
    ('dev-jvm', 'DEV #jvm', 'https://dev.to/api/articles?tag=jvm&top=7&per_page=20', 'https://dev.to/t/jvm', 'DEV', 'JAVA', 9, 60),
    ('dev-springai', 'DEV #springai', 'https://dev.to/api/articles?tag=springai&top=7&per_page=20', 'https://dev.to/t/springai', 'DEV', 'SPRING', 9, 60),
    ('dev-kotlin', 'DEV #kotlin', 'https://dev.to/api/articles?tag=kotlin&top=7&per_page=20', 'https://dev.to/t/kotlin', 'DEV', 'JAVA', 9, 60),
    ('dev-quarkus', 'DEV #quarkus', 'https://dev.to/api/articles?tag=quarkus&top=7&per_page=20', 'https://dev.to/t/quarkus', 'DEV', 'JAVA', 9, 60),
    ('oracle-jdk-releases', 'Oracle JDK Releases', 'https://java.oraclecloud.com/javaReleases?limit=100', 'https://www.oracle.com/java/technologies/downloads/', 'TRACKER', 'RELEASE', 27, 360),
    ('openjdk-builds', 'OpenJDK Early Builds', 'https://github.com/openjdk/jdk/releases.atom', 'https://github.com/openjdk/jdk/releases', 'TRACKER', 'JAVA', 18, 360),
    ('jep-index', 'JEPMap', 'https://chriswhocodes.com/jepsearch.html', 'https://chriswhocodes.com/jepmap.html', 'TRACKER', 'JAVA', 18, 360),
    ('java-champions', 'Java Champions', 'https://raw.githubusercontent.com/aalmiray/java-champions/master/java-champions.yml', 'https://javachampions.org/members.html', 'TRACKER', 'JAVA', 18, 1440),
    ('maven-advisories', 'GitHub Maven Advisories', 'https://api.github.com/advisories?ecosystem=maven&type=reviewed&per_page=100&sort=published&direction=desc', 'https://github.com/advisories?query=ecosystem%3Amaven', 'TRACKER', 'SECURITY', 18, 30),
    ('kev', 'CISA Known Exploited Vulnerabilities', 'https://www.cisa.gov/sites/default/files/feeds/known_exploited_vulnerabilities.json', 'https://www.cisa.gov/known-exploited-vulnerabilities-catalog', 'TRACKER', 'SECURITY', 18, 360),
    ('nvd-openjdk', 'NVD OpenJDK Runtime Advisories', 'https://services.nvd.nist.gov/rest/json/cves/2.0?keywordSearch=OpenJDK&keywordExactMatch', 'https://nvd.nist.gov/', 'TRACKER', 'SECURITY', 18, 180),
    ('nvd-java', 'NVD Java Runtime Advisories', 'https://services.nvd.nist.gov/rest/json/cves/2.0?keywordSearch=Oracle%20Java%20SE&keywordExactMatch', 'https://nvd.nist.gov/', 'TRACKER', 'SECURITY', 18, 180)
) AS seed(slug, name, url, site_url, source_type, primary_topic, trust_weight, fetch_interval_minutes)
WHERE NOT EXISTS (SELECT 1 FROM sources s WHERE s.url = seed.url)
ON CONFLICT (slug) DO NOTHING;
