package com.skillswap.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;
import java.nio.file.Paths;

@Configuration
public class UploadResourceConfig implements WebMvcConfigurer {
    @Value("${app.uploads.directory:uploads}") private String uploadsDirectory;

    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        String uploadLocation=Paths.get(uploadsDirectory).toAbsolutePath().normalize().toUri().toString();
        if(!uploadLocation.endsWith("/")) uploadLocation+="/";
        registry.addResourceHandler("/uploads/**").addResourceLocations(uploadLocation);
    }
}
