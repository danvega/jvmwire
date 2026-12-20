@param dev.jvmwire.domain.ArticleView article

<article class="story">
  <div class="eyebrow">
    <a href="/?topic=${article.primaryTopic().slug()}">${article.primaryTopic().label()}</a>
    @if(article.releaseVersion() != null && !article.title().contains(article.releaseVersion()))
      <code>${article.releaseVersion()}</code>
    @endif
  </div>
  <h3><a href="${article.url()}" target="_blank" rel="noopener noreferrer">${article.title()}</a></h3>
  @if(article.summary() != null && article.summary().strip().length() > 32)
    <p class="summary">${article.summary()}</p>
  @endif
  <div class="byline">
    <strong>${article.sourceName()}</strong>
    <time data-published-iso="${article.publishedIso()}" datetime="${article.publishedIso()}" title="${article.editorialDate()}">${article.relativeTime()}</time>
    @if(article.commentsUrl() != null)
      <a href="${article.commentsUrl()}" target="_blank" rel="noopener noreferrer">${article.discussionLabel()}</a>
    @endif
    @if(article.relatedCount() > 0 && article.clusterId() != null)
      <a class="related" href="/story/${article.id()}">+${article.relatedCount()} related</a>
    @endif
  </div>
</article>
