package com.rently.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import java.nio.file.Path;
import java.nio.file.Paths;

@Configuration
public class StaticResourceConfig implements WebMvcConfigurer {

    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        Path vehicleUploadRoot = Paths.get("uploads", "vehicles").toAbsolutePath().normalize();
        registry.addResourceHandler("/uploads/vehicles/**")
                .addResourceLocations("file:" + vehicleUploadRoot + "/");
    }
}
