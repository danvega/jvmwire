@import dev.jvmwire.tracker.TrackerService.*
@param String activeNav
@param String mastheadDate
@param dev.jvmwire.web.TrackerController.Board board
@param java.util.List<Entry> entries
@param java.util.List<Story> stories

@template.layout.page(
  share = dev.jvmwire.web.SocialCard.tracker(board),
  title = (entries.size() == 1 && entries.getFirst() instanceof Champion ? ((Champion)entries.getFirst()).name() + " | " : "") + board.title() + " | JVM Wire",
  activeNav = activeNav,
  mastheadDate = mastheadDate,
  content = @`
    <div class="boards" role="navigation" aria-label="Trackers">
      @for(var key : java.util.List.of("security", "jdk", "jeps", "community", "champions"))
        !{String label = switch (key) { case "security" -> "Security Radar"; case "jdk" -> "JDK Tracker"; case "jeps" -> "JEPs"; case "community" -> "Community"; default -> "Java Champions"; };}
        <a href="/${key}" aria-current="${board.path().equals("/"+key) ? "page" : "false"}">${label}</a>
      @endfor
    </div>
    <div class="tracker">
      <header class="intro">
        <div>
          <h1>${board.title()}</h1>
          @if(board.path().equals("/security"))
            <p>Recent Maven advisories and Java runtime CVEs. Check the advisory for your exact version. <a href="/?topic=security">Security news &rarr;</a></p>
          @elseif(board.path().equals("/jdk"))
            <p>Oracle JDK release notes and the latest development tags from OpenJDK. <a href="/?topic=release">All releases &rarr;</a></p>
          @elseif(board.path().equals("/jeps"))
            <p>Follow proposals from draft to delivery. Changes reflect updates observed since tracking began.</p>
          @elseif(board.path().equals("/champions"))
            <p>Explore the Java Champions directory by nomination year and country. Select a name to see their links and matching coverage.</p>
          @else
            <p>JVM stories with active discussions on Hacker News and DEV. Find the original article and join the conversation.</p>
          @endif
        </div>
      </header>
      <form method="get" action="${board.path()}" class="track-search" role="search" aria-label="Search ${board.title()}">
        <input name="q" type="search" maxlength="100" value="${board.query()}" placeholder="${board.hint()}" aria-label="${board.hint()}">
        <select name="filter" aria-label="Filter results">
          <option value="">${board.path().equals("/champions") ? "All years" : "All results"}</option>
          @for(var choice : board.choices())
            <option selected="${choice.equals(board.filter())}" value="${choice}">${choice}</option>
          @endfor
        </select>
        <button type="submit">Search</button>
        @if(!board.query().isEmpty() || !board.filter().isEmpty())
          <a href="${board.path()}">Reset</a>
        @endif
      </form>
      <div class="track-meta">
        <strong>${board.total()} ${board.total()==1 ? "result" : "results"}</strong>
        <details>
          !{boolean stalled = board.sources().stream().anyMatch(s -> s.status().equals("Update failed") || s.status().equals("Pending"));}
          <summary>${stalled ? "Partial updates · Check sources" : "Sources & updates"}</summary>
          @for(var src : board.sources())
            <div>${src.name()} · ${src.status()} @if(!src.lastUpdated().isBlank()) · Last success ${src.lastUpdated()} @endif</div>
          @endfor
        </details>
      </div>
      @if(board.path().equals("/community"))
        <div class="track-note">On Reddit
          @for(var sub : java.util.List.of("java", "SpringBoot", "Kotlin", "javahelp"))
            <a href="https://www.reddit.com/r/${sub}/" target="_blank" rel="noopener noreferrer">r/${sub} &nearr;</a>
          @endfor
        </div>
      @endif
      @if(entries.isEmpty())
        <p class="notice">No results here. <a href="${board.path()}">Clear filters</a> or check <a href="/sources">source status</a>.</p>
      @endif
      <div class="${board.path().equals("/champions") ? "people" : "track-list"}">
        @for(var entry : entries)
          <article class="track-row">
            @if(entry instanceof Advisory)
              !{var a = (Advisory)entry;}
              <div class="track-label">
                <span class="flag" data-level="${a.severity()}">${a.severity()}</span>
                @if(a.exploited()) <span class="flag" data-level="critical">Known exploited</span> @endif
                <span>${a.source()}</span><time>${a.date()}</time>
              </div>
              <div>
                <a class="record-id" href="${a.url()}" target="_blank" rel="noopener noreferrer">${a.id()} &nearr;</a>
                <h2><a href="${a.url()}" target="_blank" rel="noopener noreferrer">${a.title()}</a></h2>
                @if(!a.packages().isEmpty())
                  <details>
                    <summary>${a.packages().getFirst().artifact()} · Affected versions &amp; fixes (${a.packages().size()})</summary>
                    @for(var fix : a.packages())
                      <div class="fix">
                        <code>${fix.artifact()}</code>
                        <span>Affected ${fix.affected()}</span>
                        <strong>${fix.fixed().isBlank() ? "No fix listed" : "Fixed in " + fix.fixed()}</strong>
                      </div>
                    @endfor
                    <a href="${a.url()}" target="_blank" rel="noopener noreferrer">Check vendor references in ${a.alias().isBlank() ? a.id() : a.alias()} &nearr;</a>
                  </details>
                @else
                  <a href="${a.url()}" target="_blank" rel="noopener noreferrer">Check affected versions and vendor guidance &nearr;</a>
                @endif
              </div>
            @elseif(entry instanceof Jdk)
              !{var j = (Jdk)entry;}
              <div class="track-label">
                <span class="flag">${j.kind().equals("Early build") ? "OpenJDK" : "Oracle JDK"} ${j.line()}</span>
                <time>${j.date()}</time>
              </div>
              <div>
                <h2><a href="${j.url()}" target="_blank" rel="noopener noreferrer">${j.version()} @if(j.lts()) · LTS @endif &nearr;</a></h2>
                <span>${j.kind()}</span> · <a href="${j.url()}" target="_blank" rel="noopener noreferrer">${j.kind().equals("Early build") ? "View build tag" : "Release notes"}</a>
              </div>
            @elseif(entry instanceof Jep)
              !{var j = (Jep)entry;}
              <div class="track-label"><span class="flag">${j.status()}</span><time>${j.updated()}</time></div>
              <div>
                <h2><a href="${j.url()}" target="_blank" rel="noopener noreferrer">${j.number().length() > 5 ? "Draft " : "JEP "}${j.number()} · ${j.title()} &nearr;</a></h2>
                <span>${j.release().isEmpty() ? "No target release" : "JDK " + j.release()}</span>
                @if(!j.change().isBlank()) · <strong>${j.change()}</strong> @endif
              </div>
            @elseif(entry instanceof Champion)
              !{var c = (Champion)entry;}
              <div class="track-label"><span class="flag">${c.year()}</span> ${c.country()}</div>
              <h2><a href="/champions?q=${java.net.URLEncoder.encode(c.name(), java.nio.charset.StandardCharsets.UTF_8)}">${c.name()}</a></h2>
              @if(!c.status().isEmpty()) <div>${c.status()}</div> @endif
              @if(!c.website().isEmpty()) <a href="${c.website()}" target="_blank" rel="noopener noreferrer">Website &nearr;</a> @endif
              @if(!c.profile().isEmpty()) <a href="${c.profile()}" target="_blank" rel="noopener noreferrer">Profile &nearr;</a> @endif
            @else
              !{var d = (Discussion)entry;}
              <div class="track-label"><span class="flag">${d.platform()}</span><time>${d.date()}</time></div>
              <div>
                <h2><a href="${d.url()}" target="_blank" rel="noopener noreferrer">${d.title()} &nearr;</a></h2>
                @if(!d.author().isBlank()) ${d.author()} · @endif
                <a href="${d.comments()}" target="_blank" rel="noopener noreferrer">${d.points()} ${d.platform().equals("DEV") ? "reactions" : "points"} · Discussion &nearr;</a>
              </div>
            @endif
          </article>
        @endfor
      </div>
      @if(!stories.isEmpty())
        <h2 class="section-head"><span>Latest on JVM Wire</span></h2>
        @for(var story : stories)
          <p><a href="${story.url()}" target="_blank" rel="noopener noreferrer">${story.title()} &nearr;</a></p>
        @endfor
      @endif
      @if(board.pages()>1)
        <div class="track-pages">
          @if(board.page()>1) <a href="${board.link(board.page()-1)}">&larr; Previous</a> @endif
          <span>Page ${board.page()} of ${board.pages()}</span>
          @if(board.page()<board.pages()) <a href="${board.link(board.page()+1)}">Next &rarr;</a> @endif
        </div>
      @endif
      <div class="track-note">
        @if(board.path().equals("/security"))
          The radar covers the latest 100 reviewed <a href="https://github.com/advisories?query=ecosystem%3Amaven" target="_blank" rel="noopener noreferrer">GitHub Maven advisories</a>
          and 110 days of NVD entries mentioning Oracle Java SE or OpenJDK. A match may refer to another product.
          Flags reflect the <a href="https://www.cisa.gov/known-exploited-vulnerabilities-catalog" target="_blank" rel="noopener noreferrer">CISA Known Exploited Vulnerabilities Catalog</a>.
          Always verify applicability with <a href="https://www.oracle.com/security-alerts/" target="_blank" rel="noopener noreferrer">Oracle</a>, <a href="https://openjdk.org/groups/vulnerability/advisories/" target="_blank" rel="noopener noreferrer">OpenJDK</a>
          or the project vendor. This product uses data from the NVD API but is not endorsed or certified by the NVD.
        @elseif(board.path().equals("/jeps"))
          Indexed via <a href="https://chriswhocodes.com/jepmap.html" target="_blank" rel="noopener noreferrer">Chris Newland’s JEPMap</a>. Proposals link to <a href="https://openjdk.org/jeps/0" target="_blank" rel="noopener noreferrer">OpenJDK</a>.
        @elseif(board.path().equals("/jdk"))
          See <a href="https://www.oracle.com/java/technologies/downloads/" target="_blank" rel="noopener noreferrer">Oracle JDK downloads</a> and <a href="https://jdk.java.net/" target="_blank" rel="noopener noreferrer">OpenJDK builds</a>. Early builds are for testing.
        @elseif(board.path().equals("/champions"))
          Includes historical entries from the <a href="https://javachampions.org/members.html" target="_blank" rel="noopener noreferrer">Java Champions directory</a>.
          <a href="https://github.com/aalmiray/java-champions" target="_blank" rel="noopener noreferrer">View data and suggest corrections &nearr;</a>
        @else
          Up to 120 recent discussions. Hacker News submissions need five points. DEV posts need three reactions or two comments.
        @endif
      </div>
    </div>
  `
)
