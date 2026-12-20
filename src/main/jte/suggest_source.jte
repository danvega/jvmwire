@param String mastheadDate
@param String token
@param String name = ""
@param String siteUrl = ""
@param String feedUrl = ""
@param String error = ""

@template.layout.page(
  share = dev.jvmwire.web.SocialCard.section("/sources/suggest"),
  title = "Suggest a source | JVM Wire",
  activeNav = "sources",
  mastheadDate = mastheadDate,
  content = @`
    <section class="suggestion">
      <a class="eyebrow" href="/sources">&larr; Sources</a>
      <h1>Suggest a source</h1>
      <p>Know a blog, project, or channel that covers Java, Spring, or AI? Send it directly to the editors using this form. We review each suggestion before adding a source.</p>
      <p class="github-suggestion">Prefer to follow the review publicly?
        <a href="https://github.com/danvega/jvmwire/issues/new?template=01-source.yml" target="_blank" rel="noopener noreferrer">Suggest it on GitHub &nearr;</a>
      </p>
      @if(!error.isBlank())
        <p role="alert" class="form-error">${error}</p>
      @endif
      <form action="/sources/suggest" method="post" class="admin-form">
        <input type="hidden" name="_csrf" value="${token}">
        <div hidden><label>Leave this blank<input name="company" tabindex="-1" autocomplete="off"></label></div>
        <label>Publication name
          <input type="text" name="name" required maxlength="200" value="${name}" placeholder="Example Blog">
        </label>
        <label>Website URL
          <input type="url" name="siteUrl" required maxlength="2048" value="${siteUrl}" placeholder="https://example.org" autocapitalize="none" spellcheck="false">
        </label>
        <label><span>RSS or Atom feed URL <small>(optional)</small></span>
          <input type="url" name="feedUrl" maxlength="2048" value="${feedUrl}" placeholder="https://example.org/feed.xml" autocapitalize="none" spellcheck="false">
        </label>
        <div class="links">
          <button class="action">Send suggestion &rarr;</button>
          <a href="/sources">Cancel</a>
        </div>
      </form>
    </section>
  `
)
