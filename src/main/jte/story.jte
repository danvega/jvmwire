@param String activeNav
@param String mastheadDate
@param dev.jvmwire.domain.StoryClusterView cluster

@template.layout.page(
  share = dev.jvmwire.web.SocialCard.story(cluster.lead()),
  title = cluster.lead().title() + " | JVM Wire",
  activeNav = activeNav,
  mastheadDate = mastheadDate,
  content = @`
    !{var lead = cluster.lead();}
    <article class="detail">
      <div class="eyebrow">
        <a href="/">&larr; Front Page</a>
        <a href="/?topic=${lead.primaryTopic().slug()}">${lead.primaryTopic().label()}</a>
        @if(lead.releaseProject() != null && lead.releaseVersion() != null)
          <code>${lead.releaseProject()} ${lead.releaseVersion()}</code>
        @endif
      </div>
      <h1>${lead.title()}</h1>
      <div class="byline">
        <strong>${lead.sourceName()}</strong>
        @if(lead.author() != null && !lead.author().isBlank() && !lead.author().equals(lead.sourceName()))
          <span>${lead.author()}</span>
        @endif
        <span>${lead.editorialDate()}</span>
        <time data-published-iso="${lead.publishedIso()}" datetime="${lead.publishedIso()}">${lead.relativeTime()}</time>
      </div>
      @if(lead.summary() != null && lead.summary().strip().length() > 32)
        <p>${lead.summary()}</p>
      @endif
      <div class="links">
        <a class="action" href="${lead.url()}" target="_blank" rel="noopener noreferrer">Read original &nearr;</a>
        @if(lead.commentsUrl() != null)
          <a href="${lead.commentsUrl()}" target="_blank" rel="noopener noreferrer">${lead.discussionLabel()} &nearr;</a>
        @endif
      </div>
      @if(!cluster.related().isEmpty())
        <section class="more">
          <div class="section-head"><h2>Also covered by</h2><span class="caption">${cluster.related().size()} more</span></div>
          @for(var rel : cluster.related())
            @template.partials.article_card(article = rel)
          @endfor
        </section>
      @endif
    </article>
  `
)
