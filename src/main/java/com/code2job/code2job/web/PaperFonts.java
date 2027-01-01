package com.code2job.code2job.web;

import org.springframework.context.annotation.Configuration;
import org.springframework.http.CacheControl;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import java.time.Duration;

/** Gives the browser the same fonts the PDF uses, for devices that do not have Arial or Times. */
@Configuration
class PaperFonts implements WebMvcConfigurer {

    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        registry.addResourceHandler("/paper-fonts/**").addResourceLocations("classpath:/liberation/")
                .setCacheControl(CacheControl.maxAge(Duration.ofDays(365)));
    }
}
