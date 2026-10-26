package com.igodating.commons.postgre_repostiry;

import freemarker.cache.StrongCacheStorage;
import freemarker.template.Configuration;
import freemarker.template.Version;
import kr.pe.kwonnam.freemarkerdynamicqlbuilder.FreemarkerDynamicQlBuilder;
import kr.pe.kwonnam.freemarkerdynamicqlbuilder.FreemarkerDynamicQlBuilderFactory;
import lombok.SneakyThrows;

import java.time.Duration;

public abstract class QueryBuilderConfiguration {
    @SneakyThrows
    public static FreemarkerDynamicQlBuilder createFreemarkerDynamicQlBuilder() {
        Configuration cfg = new Configuration(new Version(freemarker.template.Configuration.getVersion().intValue()));
        cfg.setClassForTemplateLoading(QueryBuilderConfiguration.class, "/sql");
        cfg.setTemplateUpdateDelayMilliseconds(Duration.ofDays(365).toMillis());
        cfg.setCacheStorage(new StrongCacheStorage());
        cfg.setLocalizedLookup(false);
        return new FreemarkerDynamicQlBuilderFactory(cfg)
                .getFreemarkerDynamicQlBuilder();
    }
}
