package com.example.managementplatform.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/** 附件目录等应用配置。 */
@Component
@ConfigurationProperties(prefix = "app")
public class AppProperties {

    private String uploadDir = "./data/uploads";

    public String getUploadDir() {
        return uploadDir;
    }

    public void setUploadDir(String uploadDir) {
        this.uploadDir = uploadDir;
    }
}
