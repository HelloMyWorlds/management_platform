package com.example.managementplatform;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/** 管理平台后端启动入口。 */
@SpringBootApplication
@MapperScan("com.example.managementplatform.mapper")
public class ManagementPlatformApplication {

    public static void main(String[] args) {
        SpringApplication.run(ManagementPlatformApplication.class, args);
    }
}
