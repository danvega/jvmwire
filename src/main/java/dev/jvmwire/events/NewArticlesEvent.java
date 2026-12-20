package dev.jvmwire.events;

import dev.jvmwire.domain.ArticleView;
import java.util.List;

public record NewArticlesEvent(List<ArticleView> articles) {}
