@param String activeNav
@param String mastheadDate
@param java.util.List<dev.jvmwire.domain.FeedHealth> feeds
@param long healthyCount
@param long articleTotal
@param String feedback = ""

@template.layout.page(
  share = dev.jvmwire.web.SocialCard.section("/sources"),
  title = "Sources | JVM Wire",
  activeNav = activeNav,
  mastheadDate = mastheadDate,
  content = @`
    <header class="intro">
      <div>
        <div class="eyebrow">Feed health</div>
        <h1>Sources</h1>
        <p>${healthyCount} of ${feeds.size()} sources live &middot; ${articleTotal} indexed items</p>
      </div>
      <a class="action" href="/sources/suggest">Suggest a source &rarr;</a>
    </header>
    @if(!feedback.isBlank())
      <p role="status" class="saved">${feedback}</p>
    @endif
    <table aria-label="Feed status">
      <thead>
        <tr>
          <th>Publication</th><th>Topic</th><th>Type</th><th>Status</th>
          <th>Items</th><th>Latency</th><th>Last poll</th>
        </tr>
      </thead>
      <tbody>
        @for(var f : feeds)
          <tr>
            <td>
              <a href="${f.siteUrl()}" target="_blank" rel="noopener noreferrer">${f.name()} &nearr;</a>
              <a class="feed" href="${f.feedUrl()}" target="_blank" rel="noopener noreferrer">${f.feedUrl()}</a>
              @if(f.lastError() != null && !f.lastError().isBlank())
                <details><summary>Last error</summary>${f.lastError()}</details>
              @endif
            </td>
            <td data-label="Topic">${f.primaryTopic().label()}</td>
            <td data-label="Type">${f.sourceType().toString().replace('_', ' ')}</td>
            <td data-label="Status"><span class="status ${f.statusLabel()}">${f.statusLabel()}</span></td>
            <td data-label="Stories">${f.articleCount()}</td>
            <td data-label="Latency">${f.lastLatencyMs() != null ? f.lastLatencyMs() + " ms" : "N/A"}</td>
            <td data-label="Last poll">${f.relativeLastFetch()}</td>
          </tr>
        @endfor
      </tbody>
    </table>
  `
)
