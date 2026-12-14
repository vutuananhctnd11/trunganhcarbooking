package com.example.trunganhcar.config;

import com.cloudinary.Cloudinary;
import com.cloudinary.utils.ObjectUtils;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.HashMap;
import java.util.Map;

@Configuration
@RequiredArgsConstructor
public class CloudinaryConfig {

    private final CloudinaryProperties properties;

    @Bean
    public Cloudinary cloudinary() {
        Map<String, Object> config = new HashMap<>();
        config.put("cloud_name", properties.getCloudName() != null ? properties.getCloudName() : "");
        config.put("api_key", properties.getApiKey() != null ? properties.getApiKey() : "");
        config.put("api_secret", properties.getApiSecret() != null ? properties.getApiSecret() : "");
        config.put("secure", true);
        return new Cloudinary(config);
    }
}

