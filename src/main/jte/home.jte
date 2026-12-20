@param String activeNav
@param String mastheadDate
@param String lastSyncClock
@param String lastSyncRelative
@param int connectedClients
@param dev.jvmwire.service.NewsService.FrontPage frontPage
@param boolean filteredView
@param dev.jvmwire.domain.Topic activeTopic
@param String query
@param java.util.List<dev.jvmwire.domain.ArticleView> filteredArticles

@template.layout.page(
  share = dev.jvmwire.web.SocialCard.front(activeTopic, query),
  title = activeTopic != null ? activeTopic.label() + " | JVM Wire" : !query.isBlank() ? "Search | JVM Wire" : "JVM Wire | Java, Spring & AI News",
  activeNav = activeNav,
  mastheadDate = mastheadDate,
  query = query,
  content = @`
    @if(filteredView)
      <header class="intro">
        <div>
          <a class="eyebrow" href="/">&larr; Front Page</a>
          <h1>${activeTopic != null ? activeTopic.label() : "Search"}@if(!query.isBlank()) &ldquo;${query}&rdquo;@endif</h1>
        </div>
        <span class="caption">${filteredArticles.size()} ${filteredArticles.size() == 1 ? "story" : "stories"}</span>
      </header>
      @if("release".equals(activeNav) || "security".equals(activeNav) || "java".equals(activeNav))
        <div class="boards">
          <a href="/jdk">JDK Tracker &rarr;</a>
          <a href="/jeps">JEPs &rarr;</a>
          <a href="/security">Security Radar &rarr;</a>
          <a href="/champions">Java Champions &rarr;</a>
        </div>
      @endif
      @if(filteredArticles.isEmpty())
        <p class="notice">No matching stories. Try a different keyword or browse <a href="/">the front page</a>.</p>
      @else
        <div class="archive">
          @for(var article : filteredArticles)
            @template.partials.article_card(article = article)
          @endfor
        </div>
      @endif
    @elseif(frontPage.lead() == null)
      <div class="notice" id="waiting-for-feed">
        <h1>Waiting for the first stories</h1>
        <p>Check <a href="/sources">feed status</a> while the wire connects.</p>
      </div>
    @else
      !{var lead = frontPage.lead().lead();}
      <div class="front">
        <div class="features">
          <article class="lead">
            <div class="lead-text">
              <div class="eyebrow">
                <span class="flag">Top story</span>
                <a href="/?topic=${lead.primaryTopic().slug()}">${lead.primaryTopic().label()}</a>
              </div>
              <h1 class="${lead.title().length() > 65 ? "long" : ""}">
                <a href="${lead.url()}" target="_blank" rel="noopener noreferrer">${lead.title()}</a>
              </h1>
              @if(lead.summary() != null && lead.summary().strip().length() > 32)
                !{String deck = lead.summary().replaceFirst("(?s)^(.{80,230}?[.!?])\\s+.*$", "$1");}
                <p class="deck">${deck}</p>
              @endif
              <div class="byline">
                <strong>${lead.sourceName()}</strong>
                <time data-published-iso="${lead.publishedIso()}" datetime="${lead.publishedIso()}" title="${lead.editorialDate()}">${lead.relativeTime()}</time>
                @if(lead.commentsUrl() != null)
                  <a href="${lead.commentsUrl()}" target="_blank" rel="noopener noreferrer">${lead.discussionLabel()}</a>
                @endif
              </div>
            </div>
            <a class="art" href="/story/${lead.id()}" aria-label="Story details for ${lead.title()}">
              <img src="/wire.svg#${lead.primaryTopic().slug()}" alt="" fetchpriority="high">
            </a>
          </article>
          @if(!frontPage.lead().related().isEmpty())
            <div class="coverage">
              <a class="caption" href="/story/${lead.id()}">
                <svg viewBox="0 0 24 24"><path d="m12 2 10 5-10 5L2 7Zm-10 10 10 5 10-5M2 17l10 5 10-5"/></svg>
                Also covered by
              </a>
              @for(var rel : frontPage.lead().related())
                <a href="${rel.url()}" target="_blank" rel="noopener noreferrer" title="${rel.title()}">${rel.sourceName()} &nearr;</a>
              @endfor
              <a class="all" href="/story/${lead.id()}">Full coverage &rarr;</a>
            </div>
          @endif
          <div class="secondary">
            @for(var story : frontPage.secondaryLeads())
              @template.partials.article_card(article = story)
            @endfor
          </div>
        </div>

        <aside class="rail">
          <section id="wire" aria-label="Live Wire">
            <div class="section-head">
              <h2><svg viewBox="0 0 24 24"><path d="M1 12h5l4-10 4 20 4-10h5"/></svg>Live Wire</h2>
              <span class="caption">${frontPage.last24hCount()} in 24h</span>
            </div>
            <div id="live-wire-list">
              @for(var item : frontPage.liveWire())
                @template.partials.wire_item(article = item)
              @endfor
            </div>
            <div class="pager" hidden>
              <button id="newer" aria-controls="live-wire-list">&larr; Newer</button>
              <span role="status"></span>
              <button id="older" aria-controls="live-wire-list">Older &rarr;</button>
            </div>
          </section>

          <section class="radar">
            <div class="section-head">
              <h2>Release Radar</h2>
              <a href="/?topic=release">View all &rarr;</a>
            </div>
            @for(var rel : frontPage.releases())
              <a class="release" href="${rel.url()}" title="${rel.title()}" target="_blank" rel="noopener noreferrer">
                <span>
                  ${rel.releaseProject() != null ? rel.releaseProject() : rel.title()}
                  @if(rel.releaseProject() != null && frontPage.releases().stream().anyMatch(other -> other.id() != rel.id() && rel.releaseProject().equals(other.releaseProject()) && java.util.Objects.equals(rel.releaseVersion(), other.releaseVersion())))
                    <small>${rel.sourceName()}</small>
                  @endif
                </span>
                @if(rel.releaseVersion() != null && (rel.releaseProject() != null || !rel.title().contains(rel.releaseVersion())))
                  <code>${rel.releaseVersion()}</code>
                @endif
                <time data-published-iso="${rel.publishedIso()}" datetime="${rel.publishedIso()}">${rel.relativeTime()}</time>
              </a>
            @endfor
            @if(frontPage.releases().isEmpty())
              <p>No releases yet.</p>
            @endif
          </section>
        </aside>
      </div>
      <div class="beats">
        @for(var slug : java.util.List.of("spring", "java", "ai"))
          !{var stories = slug.equals("spring") ? frontPage.springStories() : slug.equals("java") ? frontPage.javaStories() : frontPage.aiStories();}
          <section id="section-${slug}">
            <div class="section-head">
              <h2><a href="/?topic=${slug}">${slug.equals("spring") ? "Spring" : slug.equals("java") ? "Java & JVM" : "AI, Agents & MCP"} <span>&rarr;</span></a></h2>
            </div>
            @for(var article : stories)
              @template.partials.article_card(article = article)
            @endfor
            @if(stories.isEmpty())
              <p>No other stories yet.</p>
            @endif
          </section>
        @endfor
      </div>
      <div class="sync">
        <a href="/sources">${frontPage.healthySources()} of ${frontPage.totalSources()} sources live</a>
        <span>Last sync ${lastSyncClock}</span>
        <a href="/agents">Read JVM Wire via MCP &rarr;</a>
      </div>
    @endif
  `
)
