package com.example.managementplatform.controller;

import com.example.managementplatform.bean.BaseResp;
import java.util.Map;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class HealthController {

    /**
     * 检查 HTTP 服务是否可用。
     *
     * @return 当前服务的运行状态
     */
    @GetMapping("/api/health")
    public BaseResp<Map<String, String>> health() {
        return BaseResp.success(Map.of("status", "UP"));
    }
}
