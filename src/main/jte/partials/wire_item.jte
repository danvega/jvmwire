@param dev.jvmwire.domain.ArticleView article

<article class="wire-item" data-id="${article.id()}">
  <div class="byline">
    <time data-published-iso="${article.publishedIso()}" datetime="${article.publishedIso()}" title="${article.editorialDate()}">${article.relativeTime()}</time>
    <span>${article.sourceName()}</span>
    @if(article.commentsUrl() != null)
      <a href="${article.commentsUrl()}" target="_blank" rel="noopener noreferrer">${article.discussionLabel()}</a>
    @endif
    @if(article.relatedCount() > 0)
      <a href="/story/${article.id()}">+${article.relatedCount()} related</a>
    @endif
  </div>
  <h3><a href="${article.url()}" target="_blank" rel="noopener noreferrer">${article.title()}</a></h3>
</article>
