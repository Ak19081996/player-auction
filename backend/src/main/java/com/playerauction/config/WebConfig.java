package com.playerauction.config;

import java.io.IOException;
import java.time.Duration;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.Resource;
import org.springframework.http.CacheControl;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;
import org.springframework.web.servlet.resource.PathResourceResolver;

/** Serves the built Angular app from the same address as the API. */
@Configuration
class WebConfig implements WebMvcConfigurer {

  private static final String APP = "classpath:/static/";

  @Override
  public void addResourceHandlers(ResourceHandlerRegistry registry) {
    // Angular puts a hash in these names, so they never change.
    registry.addResourceHandler("/*.js", "/*.css").addResourceLocations(APP)
        .setCacheControl(CacheControl.maxAge(Duration.ofDays(365)).immutable());
    registry.addResourceHandler("/media/**").addResourceLocations(APP + "media/")
        .setCacheControl(CacheControl.maxAge(Duration.ofDays(365)).immutable());
    registry.addResourceHandler("/**").addResourceLocations(APP)
        .setCacheControl(CacheControl.noCache())
        .resourceChain(false).addResolver(new AppPages());
  }

  /** Any address that is not a file is a page inside the Angular app. */
  private static class AppPages extends PathResourceResolver {

    @Override
    protected Resource getResource(String path, Resource location) throws IOException {
      Resource file = path.isEmpty() ? null : super.getResource(path, location);
      if (file != null) return file;
      boolean page = !path.startsWith("api/") && !path.contains(".");
      Resource index = location.createRelative("index.html");
      return page && index.exists() ? index : null;
    }
  }
}
