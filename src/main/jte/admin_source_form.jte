@param String mastheadDate
@param String token
@param String slug
@param dev.jvmwire.domain.SourceSettings form
@param boolean fixed
@param String error
@param Long suggestionId = null

@template.layout.page(
  title = (slug.isEmpty() ? "Add source" : "Edit source") + " | JVM Wire",
  activeNav = "sources",
  mastheadDate = mastheadDate,
  analytics = false,
  content = @`
    <header class="intro">
      <div>
        <a href="/admin/sources" class="eyebrow">&larr; Manage sources</a>
        <h1>${slug.isEmpty() ? "Add source" : "Edit source"}</h1>
      </div>
      @if(!slug.isEmpty())
        <code>${slug}</code>
      @endif
    </header>
    @if(suggestionId != null)
      <p class="review-note">Reader suggestion. Check the website, feed, and topic before adding this source.</p>
    @endif
    @if(!error.isBlank())
      <p class="form-error" role="alert">${error}</p>
    @endif
    <form method="post" action="${slug.isEmpty() ? "/admin/sources" : "/admin/sources/" + slug}" class="admin-form editor">
      <input type="hidden" name="_csrf" value="${token}">
      @if(suggestionId != null)
        <input type="hidden" name="suggestionId" value="${suggestionId}">
      @endif
      <fieldset>
        <legend>Publication</legend>
        <label>Source name
          <input name="name" required maxlength="200" value="${form.name()}" placeholder="Example Blog">
        </label>
        <label>Website URL
          <input type="url" name="siteUrl" required maxlength="2048" value="${form.siteUrl()}" placeholder="https://example.org">
        </label>
        <label>Feed URL
          <input type="url" name="url" required readonly="${fixed}" maxlength="2048" value="${form.url()}" placeholder="https://example.org/feed.xml">
          <small>${fixed ? "This integration uses a fixed endpoint." : "Use a public HTTPS feed. Both URLs appear on the Sources page."}</small>
        </label>
        <label>Format
          <select name="sourceType" required>
            @if(fixed)
              <option value="${form.sourceType().name()}">${form.sourceType().name()}</option>
            @else
              <option value="DEV" selected="${form.sourceType() == dev.jvmwire.domain.SourceType.DEV}">DEV ranked articles</option>
              <option value="RSS_ATOM" selected="${form.sourceType() == dev.jvmwire.domain.SourceType.RSS_ATOM}">RSS or Atom</option>
              <option value="GITHUB_RELEASE" selected="${form.sourceType() == dev.jvmwire.domain.SourceType.GITHUB_RELEASE}">GitHub releases</option>
              <option value="YOUTUBE_ATOM" selected="${form.sourceType() == dev.jvmwire.domain.SourceType.YOUTUBE_ATOM}">YouTube channel feed</option>
            @endif
          </select>
        </label>
      </fieldset>
      <fieldset>
        <legend>Coverage &amp; polling</legend>
        <label>Primary topic
          <select name="primaryTopic" required>
            @for(var topic : dev.jvmwire.domain.Topic.values())
              <option value="${topic.name()}" selected="${topic == form.primaryTopic()}">${topic.label()}</option>
            @endfor
          </select>
        </label>
        <div class="number-fields">
          <label>Weight
            <input type="number" name="trustWeight" required min="0" max="100" value="${form.trustWeight()}">
            <small>Higher values raise story ranking. Most feeds use 10 to 30.</small>
          </label>
          <label>Interval (minutes)
            <input type="number" name="fetchIntervalMinutes" required min="5" max="10080" value="${form.fetchIntervalMinutes()}">
            <small>JVM Wire checks for due feeds every five minutes.</small>
          </label>
        </div>
        <label>Polling
          <select name="enabled">
            <option value="true" selected="${form.enabled()}">Enabled</option>
            <option value="false" selected="${!form.enabled()}">Disabled</option>
          </select>
          <small>Disabling a source keeps its archived stories.</small>
        </label>
      </fieldset>
      <div class="links">
        <button class="action">${slug.isEmpty() ? "Add source" : "Save changes"}</button>
        <a href="/admin/sources">Cancel</a>
      </div>
    </form>
  `
)
