package com.example.managementplatform.controller;

import cn.dev33.satoken.stp.StpUtil;
import com.example.managementplatform.bean.BaseResp;
import com.example.managementplatform.entity.Notice;
import com.example.managementplatform.service.NoticeService;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** 当前用户的站内通知。 */
@RestController
@RequestMapping("/api/notices")
public class NoticeController {

    private final NoticeService noticeService;

    public NoticeController(NoticeService noticeService) {
        this.noticeService = noticeService;
    }

    @GetMapping
    public BaseResp<List<Notice>> mine() {
        return BaseResp.success(noticeService.mine(StpUtil.getLoginIdAsLong()));
    }

    @PostMapping("/{id}/read")
    public BaseResp<Void> read(@PathVariable Long id) {
        noticeService.read(id, StpUtil.getLoginIdAsLong());
        return BaseResp.success(null);
    }
}
