package com.example.managementplatform.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.example.managementplatform.bean.BaseResp;
import com.example.managementplatform.dto.StatsModels.StatsView;
import com.example.managementplatform.service.StatsService;
import java.nio.charset.StandardCharsets;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** 统计汇总。 */
@RestController
@RequestMapping("/api/stats")
public class StatsController {

    private final StatsService statsService;

    public StatsController(StatsService statsService) {
        this.statsService = statsService;
    }

    @GetMapping
    @SaCheckPermission("stats")
    public BaseResp<StatsView> current(@RequestParam(required = false) String month,
            @RequestParam(required = false) String scope, @RequestParam(required = false) String from,
            @RequestParam(required = false) String to) {
        return BaseResp.success(statsService.current(month, scope, from, to));
    }

    @GetMapping("/export")
    @SaCheckPermission("stats")
    public ResponseEntity<byte[]> export(@RequestParam(required = false) String month,
            @RequestParam(required = false) String scope, @RequestParam(required = false) String from,
            @RequestParam(required = false) String to) {
        ContentDisposition disposition = ContentDisposition.attachment()
                .filename("bills.csv", StandardCharsets.UTF_8)
                .build();
        return ResponseEntity.ok()
                .contentType(new MediaType("text", "csv", StandardCharsets.UTF_8))
                .header(HttpHeaders.CONTENT_DISPOSITION, disposition.toString())
                .body(statsService.export(month, scope, from, to));
    }
}
