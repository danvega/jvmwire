@import dev.jvmwire.web.Analytics
@import dev.jvmwire.web.Assets
@param String title = "JVM Wire — Java, Spring & AI"
@param String activeNav = "all"
@param String mastheadDate = ""
@param String query = ""
@param dev.jvmwire.web.SocialCard share = null
@param boolean analytics = true
@param gg.jte.Content content

<!doctype html>
<html lang="en" data-edition="machines">
<head>
  <meta charset="utf-8">
  <meta name="viewport" content="width=device-width, initial-scale=1">
  <title>${title}</title>
  @if(share != null)
    <meta name="description" content="${share.description()}">
    <link rel="canonical" href="${share.url()}">
    <meta property="og:site_name" content="JVM Wire">
    <meta property="og:type" content="${share.type()}">
    <meta property="og:url" content="${share.url()}">
    <meta property="og:title" content="${title}">
    <meta property="og:description" content="${share.description()}">
    <meta property="og:image" content="${share.imageUrl()}">
    <meta property="og:image:secure_url" content="${share.imageUrl()}">
    <meta property="og:image:type" content="image/png">
    <meta property="og:image:width" content="1200">
    <meta property="og:image:height" content="630">
    <meta property="og:image:alt" content="${share.alt()}">
    <meta name="twitter:card" content="summary_large_image">
    <meta name="twitter:title" content="${title}">
    <meta name="twitter:description" content="${share.description()}">
    <meta name="twitter:image" content="${share.imageUrl()}">
    <meta name="twitter:image:alt" content="${share.alt()}">
  @else
    <meta name="robots" content="noindex,nofollow">
  @endif
  <link rel="icon" type="image/svg+xml" href="/favicon.svg">
  <link rel="alternate" type="application/rss+xml" title="JVM Wire RSS" href="/rss.xml">
  <link rel="alternate" type="application/atom+xml" title="JVM Wire Atom" href="/atom.xml">
  <link rel="preload" href="/fonts/inter.woff2" as="font" type="font/woff2" crossorigin="anonymous">
  <link rel="preload" href="/fonts/newsreader.woff2" as="font" type="font/woff2" crossorigin="anonymous">
  @if(analytics && Analytics.enabled())
    <script async src="https://www.googletagmanager.com/gtag/js?id=${Analytics.measurementId()}"></script>
    <%-- Analytics only accepts IDs shaped like G-ABC123, so the raw value is safe here. --%>
    <script>
      window.dataLayer = window.dataLayer || [];
      function gtag(){dataLayer.push(arguments);}
      gtag('js', new Date());
      gtag('config', '$unsafe{Analytics.measurementId()}', {allow_google_signals: false, allow_ad_personalization_signals: false});
    </script>
  @endif
  <script src="${Assets.SCRIPT}"></script>
  <link rel="stylesheet" href="${Assets.STYLES}">
  <link rel="stylesheet" href="${Assets.EDITIONS}">
</head>
<body>
  <a class="skip" href="#content">Skip to stories</a>
  <header class="shell">
    <div class="masthead">
      <div class="edition">
        <span id="live-status-pill" role="status"><span id="live-status-text">Connecting</span></span>
        <span class="date">${mastheadDate}</span>
      </div>
      <a class="brand" href="/" aria-label="JVM Wire home">JVM<i>Wire</i></a>
      <div class="utilities">
        <a href="/agents" class="${"agents".equals(activeNav) ? "active" : ""}">
          <svg viewBox="0 0 24 24"><path d="m7 6-6 6 6 6m10-12 6 6-6 6M14 3l-4 18"/></svg>
          For Agents
        </a>
        <a href="/rss.xml" aria-label="RSS feed">
          <svg viewBox="0 0 24 24"><circle cx="5" cy="19" r="1.4" fill="currentColor"/><path d="M4 4a16 16 0 0 1 16 16M4 11a9 9 0 0 1 9 9"/></svg>
          RSS
        </a>
        <details id="edition-picker">
          <summary aria-label="Choose a theme" title="Choose a theme">
            <svg aria-hidden="true" viewBox="0 0 24 24"><rect x="3" y="3" width="18" height="18" rx="2"/><path d="M3 9h18m-7 0v12"/></svg>
            <span>Themes</span>
          </summary>
          <div class="edition-choices" role="group" aria-label="Reading theme">
            <button type="button" data-choice="newspaper" aria-pressed="false">
              <span class="sample" aria-hidden="true"></span>
              <span><strong>Newspaper</strong><small>Classic front page</small></span>
            </button>
            <button type="button" data-choice="minimal" aria-pressed="false">
              <span class="sample" aria-hidden="true"></span>
              <span><strong>Minimal</strong><small>Compact reading list</small></span>
            </button>
            <button type="button" data-choice="machines" aria-pressed="true">
              <span class="sample" aria-hidden="true"></span>
              <span><strong>Small Machines</strong><small>Retro desktop</small></span>
            </button>
            <a class="theme-credit" href="https://pressworks.dev/templates/small-machines" target="_blank" rel="noopener noreferrer">Themes by Pressworks &nearr;</a>
          </div>
        </details>
        <button id="theme-toggle" aria-label="Toggle dark mode">
          <svg class="moon" viewBox="0 0 24 24"><path d="M20.8 14a9 9 0 0 1-11-11 9.2 9.2 0 1 0 11 11Z"/></svg>
          <svg class="sun" viewBox="0 0 24 24"><circle cx="12" cy="12" r="4"/><path d="M12 2v2m0 16v2M2 12h2m16 0h2M5 5l1 1m12 12 1 1M5 19l1-1M18 6l1-1"/></svg>
        </button>
      </div>
    </div>
    <nav aria-label="Sections">
      <button id="menu-toggle" aria-expanded="false" aria-controls="sections">
        <svg viewBox="0 0 24 24"><path d="M2 5h20M2 12h20M2 19h20"/></svg>
        Sections
      </button>
      <div id="sections">
        @for(var slug : java.util.List.of("all", "spring", "java", "ai", "mcp", "release", "security", "jdk", "community", "sources"))
          !{String label = switch (slug) { case "all" -> "Front Page"; case "java" -> "Java & JVM"; case "sources" -> "Sources"; case "jdk" -> "JDK"; case "community" -> "Community"; default -> dev.jvmwire.domain.Topic.fromParam(slug).orElseThrow().label(); };}
          <a href="${slug.equals("all") ? "/" : java.util.Set.of("sources","security","jdk","community").contains(slug) ? "/" + slug : "/?topic=" + slug}" aria-current="${slug.equals(activeNav) ? "page" : "false"}">${label}</a>
        @endfor
        <a class="compact" href="/agents" aria-current="${"agents".equals(activeNav) ? "page" : "false"}">For Agents</a>
        <a class="compact" href="/rss.xml">RSS</a>
      </div>
      <form action="/" method="get" role="search">
        <button aria-label="Search"><svg viewBox="0 0 24 24"><circle cx="10" cy="10" r="7"/><path d="m15 15 6 6"/></svg></button>
        <input id="wire-search-input" type="search" name="q" value="${query}" aria-label="Search stories" placeholder="Search stories" autocomplete="off" aria-keyshortcuts="/">
        <kbd>/</kbd>
      </form>
    </nav>
  </header>
  <main id="content" class="shell">
    <button id="new-stories-banner" hidden>New stories</button>
    ${content}
  </main>
  <footer class="shell">
    <div class="signature">
      <a class="brand" href="/">JVM<i>Wire</i></a>
      <a class="theme-credit" href="https://pressworks.dev/templates/small-machines" target="_blank" rel="noopener noreferrer">Themes by Pressworks &nearr;</a>
    </div>
    <div class="links">
      <a href="/">Front Page</a>
      <a href="/security">Security Radar</a>
      <a href="/jdk">JDK Tracker</a>
      <a href="/jeps">JEPs</a>
      <a href="/community">Community</a>
      <a href="/champions">Java Champions</a>
      <a href="/sources">Sources</a>
      <a href="/agents">For Agents</a>
      <a href="/api/articles">JSON API</a>
      <a href="/rss.xml">RSS</a>
      <a href="/atom.xml">Atom</a>
      <a href="https://github.com/danvega/jvmwire" target="_blank" rel="noopener noreferrer">GitHub &nearr;</a>
      <a href="/privacy">Privacy</a>
    </div>
  </footer>
</body>
</html>
