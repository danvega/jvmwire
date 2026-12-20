@param String mastheadDate
@param String token
@param java.util.List<dev.jvmwire.domain.FeedHealth> feeds
@param long enabledCount
@param java.util.List<dev.jvmwire.persistence.SuggestionRepository.Suggestion> suggestions
@param String message = ""

@template.layout.page(
  title = "Manage sources | JVM Wire",
  activeNav = "sources",
  mastheadDate = mastheadDate,
  analytics = false,
  content = @`
    <header class="intro">
      <div>
        <a class="eyebrow" href="/sources">&larr; Feed health</a>
        <h1>Manage sources</h1>
        <p>${enabledCount} enabled &middot; ${feeds.size() - enabledCount} disabled</p>
      </div>
      <div class="links">
        <form action="/admin/logout" method="post">
          <input type="hidden" name="_csrf" value="${token}">
          <button>Sign out</button>
        </form>
        <a class="action" href="/admin/sources/new">+ Add source</a>
      </div>
    </header>
    @if(!message.isBlank())
      <p role="status" class="saved">${message}</p>
    @endif
    @if(!suggestions.isEmpty())
      <details class="suggestions" open>
        <summary>Reader suggestions (${suggestions.size()})</summary>
        @for(var item : suggestions)
          <div class="suggestion-row">
            <div>
              <strong>${item.name()}</strong>
              <span class="feed">${item.siteUrl()}</span>
              @if(!item.feedUrl().isEmpty())
                <span class="feed">${item.feedUrl()}</span>
              @endif
            </div>
            <form action="/admin/suggestions/${item.id()}/dismiss" method="post" class="links">
              <input type="hidden" name="_csrf" value="${token}">
              <a href="/admin/sources/new?suggestionId=${item.id()}" class="action">Review &rarr;</a>
              <button>Dismiss</button>
            </form>
          </div>
        @endfor
      </details>
    @endif
    <div class="source-bar">
      <label>Find
        <input type="search" id="filter-sources" placeholder="Name, topic or URL" autocomplete="off">
      </label>
      <select id="filter-state" aria-label="Filter by status">
        <option value="">All sources</option>
        <option value="true">Enabled</option>
        <option value="false">Disabled</option>
      </select>
      <form action="/sources/refresh" method="post">
        <input type="hidden" name="_csrf" value="${token}">
        <button>Refresh all feeds</button>
      </form>
    </div>
    <table class="source-list" aria-label="Manage sources">
      <thead>
        <tr><th>Source</th><th>Topic</th><th>Polling</th><th>Weight</th><th>Status</th><th>Actions</th></tr>
      </thead>
      <tbody>
        @for(var f : feeds)
          <tr id="feed-${f.slug()}" data-enabled="${Boolean.toString(f.enabled())}">
            <td>
              <a href="/admin/sources/${f.slug()}/edit">${f.name()}</a>
              <span class="feed">${f.feedUrl()}</span>
            </td>
            <td data-label="Topic">${f.primaryTopic().label()}</td>
            <td data-label="Polling">${f.fetchIntervalMinutes()} min</td>
            <td data-label="Weight">${f.trustWeight()}</td>
            <td data-label="Status"><span class="status ${f.statusLabel()}">${f.enabled() ? f.statusLabel() : "DISABLED"}</span></td>
            <td class="source-actions">
              <form action="/admin/sources/${f.slug()}/enabled" method="post">
                <input type="hidden" name="_csrf" value="${token}">
                <input type="hidden" name="enabled" value="${Boolean.toString(!f.enabled())}">
                <a href="/admin/sources/${f.slug()}/edit" aria-label="Edit ${f.name()}">Edit</a>
                <button aria-label="${f.enabled() ? "Disable" : "Enable"} ${f.name()}">${f.enabled() ? "Disable" : "Enable"}</button>
              </form>
            </td>
          </tr>
        @endfor
      </tbody>
    </table>
    <p class="notice" id="empty-filter" hidden>No sources match these filters.</p>
  `
)
