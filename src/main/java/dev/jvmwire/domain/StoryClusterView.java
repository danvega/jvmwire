package dev.jvmwire.domain;

import java.util.List;

public record StoryClusterView(
        long clusterId,
        ArticleView lead,
        List<ArticleView> related
) {}
