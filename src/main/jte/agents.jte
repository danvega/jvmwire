@param String activeNav
@param String mastheadDate
@param String mcpEndpoint
@param String siteUrl

@template.layout.page(
  share = dev.jvmwire.web.SocialCard.section("/agents"),
  title = "For Agents | JVM Wire",
  activeNav = activeNav,
  mastheadDate = mastheadDate,
  content = @`
    <header class="intro">
      <div>
        <div class="eyebrow">For agents</div>
        <h1>JVM Wire MCP server</h1>
        <p>Search stories, follow releases and compare coverage. Modern MCP clients (2026-07-28) can send requests directly. Existing Streamable HTTP clients can still initialize a session at the same URL.</p>
      </div>
    </header>

    <div class="agents-columns">
      <div class="agents-left">
        <div class="clip-block">
          <div class="clip-head">
            <span>Endpoint URL</span>
            <button type="button" aria-live="polite" data-copy-target="mcp-url">Copy</button>
          </div>
          <pre id="mcp-url">${mcpEndpoint}</pre>
        </div>

        <div class="clip-block">
          <div class="clip-head">
            <span>Client configuration (JSON)</span>
            <button type="button" aria-live="polite" data-copy-target="mcp-json">Copy</button>
          </div>
          <pre id="mcp-json">{
  "mcpServers": {
    "jvm-wire": {
      "url": "${mcpEndpoint}"
    }
  }
}</pre>
        </div>

        <div class="clip-block">
          <div class="clip-head">
            <span>Discover the server (curl)</span>
            <button type="button" aria-live="polite" data-copy-target="mcp-curl">Copy</button>
          </div>
          <pre id="mcp-curl">curl -i -X POST ${mcpEndpoint} \
  -H "Content-Type: application/json" \
  -H "Accept: application/json, text/event-stream" \
  -H "MCP-Protocol-Version: 2026-07-28" \
  -H "Mcp-Method: server/discover" \
  -d '{
    "jsonrpc": "2.0",
    "id": 1,
    "method": "server/discover",
    "params": {
      "_meta": {
        "io.modelcontextprotocol/protocolVersion": "2026-07-28",
        "io.modelcontextprotocol/clientCapabilities": {},
        "io.modelcontextprotocol/clientInfo": { "name": "curl-test", "version": "1.0.0" }
      }
    }
  }'</pre>
        </div>
      </div>

      <div class="agents-right">
        <h2 class="section-head"><span>Available tools</span></h2>
        <div class="spec-entry">
          <div class="spec-name">get_latest_news</div>
          <p class="spec-desc">Newest stories with optional <code>topic</code> filter and ISO-8601 <code>since</code> cursor for incremental polling.</p>
        </div>
        <div class="spec-entry">
          <div class="spec-name">search_news</div>
          <p class="spec-desc">Full-text search across headlines, summaries, release projects, and version numbers.</p>
        </div>
        <div class="spec-entry">
          <div class="spec-name">get_story_cluster</div>
          <p class="spec-desc">Lead story together with all related outlets grouped into the same story cluster.</p>
        </div>
        <div class="spec-entry">
          <div class="spec-name">get_release_radar</div>
          <p class="spec-desc">Recent releases tracked across Spring, Oracle JDK, Kotlin, Scala, Quarkus, Gradle, AI, MCP and other JVM projects.</p>
        </div>
        <div class="spec-entry">
          <div class="spec-name">list_sources</div>
          <p class="spec-desc">Inspect every feed with live status, story count, and last poll timestamp.</p>
        </div>

        <div class="spec-entry">
          <div class="spec-name">get_security_advisories</div>
          <p class="spec-desc">Recent Maven and Java runtime advisories with affected ranges, published fixes and CISA KEV matches. Verify against the source.</p>
        </div>
        <div class="spec-entry">
          <div class="spec-name">get_jdk_releases</div>
          <p class="spec-desc">Oracle JDK release notes and OpenJDK development tags.</p>
        </div>
        <div class="spec-entry">
          <div class="spec-name">search_jeps</div>
          <p class="spec-desc">Find JDK Enhancement Proposals by number, title or JDK release and track status changes.</p>
        </div>
        <div class="spec-entry">
          <div class="spec-name">find_java_champions</div>
          <p class="spec-desc">Search the Java Champions directory by name, country or nomination year.</p>
        </div>
        <div class="spec-entry">
          <div class="spec-name">get_community_discussions</div>
          <p class="spec-desc">Find JVM discussions on DEV and Hacker News with links to the original story and comments.</p>
        </div>
        <h2 class="section-head"><span>Resources</span></h2>
        <div class="spec-entry">
          <div class="spec-name">news://brief/today</div>
          <p class="spec-desc">Markdown daily briefing covering the past 24 hours across Java, Spring, AI, and MCP.</p>
        </div>
        <div class="spec-entry">
          <div class="spec-name">news://releases/latest</div>
          <p class="spec-desc">Markdown release bulletin of the newest tracked JVM and AI releases.</p>
        </div>
      </div>
    </div>
  `
)
