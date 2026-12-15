package com.animeartshop.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.http.CacheControl;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.util.concurrent.TimeUnit;

/** Creates the storage folders and serves watermarked previews at /previews/... (public). */
@Configuration
public class WebConfig implements WebMvcConfigurer {
    private final AppProperties props;
    private final AdminSessionInterceptor adminSessions;

    public WebConfig(AppProperties props, AdminSessionInterceptor adminSessions) {
        this.props = props;
        this.adminSessions = adminSessions;
        try {
            Files.createDirectories(props.privateDir());
            Files.createDirectories(props.previewDir());
            Files.createDirectories(props.tmpDir());
        } catch (IOException e) {
            throw new UncheckedIOException("Could not create storage folders in " + props.storageDir(), e);
        }
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(adminSessions)
                .addPathPatterns("/api/admin/**")
                .excludePathPatterns("/api/admin/login");
    }

    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        // Only the previews folder is public. storage/private is never served directly.
        registry.addResourceHandler("/previews/**")
                .addResourceLocations(props.previewDir().toUri().toString())
                .setCacheControl(CacheControl.maxAge(5, TimeUnit.MINUTES));
    }
}
