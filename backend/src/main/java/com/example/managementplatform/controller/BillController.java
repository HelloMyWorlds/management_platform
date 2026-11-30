package com.example.managementplatform.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.example.managementplatform.bean.BaseResp;
import com.example.managementplatform.dto.BillModels.AttachmentView;
import com.example.managementplatform.dto.BillModels.BillPage;
import com.example.managementplatform.dto.BillModels.BillRequest;
import com.example.managementplatform.dto.BillModels.BillView;
import com.example.managementplatform.dto.BillModels.RejectRequest;
import com.example.managementplatform.entity.BillAttachment;
import com.example.managementplatform.service.AttachmentService;
import com.example.managementplatform.service.BillService;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.List;
import javax.validation.Valid;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

/** 账单、审核和附件。 */
@RestController
@RequestMapping("/api/bills")
public class BillController {

    private final BillService billService;
    private final AttachmentService attachmentService;

    public BillController(BillService billService, AttachmentService attachmentService) {
        this.billService = billService;
        this.attachmentService = attachmentService;
    }

    @GetMapping
    @SaCheckPermission("bills")
    public BaseResp<BillPage> mine(@RequestParam(required = false) String month,
            @RequestParam(required = false) String type, @RequestParam(required = false) String status,
            @RequestParam(required = false) String department, @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String from, @RequestParam(required = false) String to) {
        return BaseResp.success(billService.mine(month, type, status, department, keyword, from, to));
    }

    @GetMapping("/review")
    public BaseResp<List<BillView>> review(@RequestParam(required = false) String month,
            @RequestParam(required = false) String type, @RequestParam(required = false) String status,
            @RequestParam(required = false) String department, @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String from, @RequestParam(required = false) String to) {
        return BaseResp.success(billService.review(month, type, status, department, keyword, from, to));
    }

    @GetMapping("/{id:\\d+}")
    public BaseResp<BillView> detail(@PathVariable Long id) {
        return BaseResp.success(billService.detail(id));
    }

    @PostMapping
    @SaCheckPermission("entry")
    public BaseResp<BillView> create(@Valid @RequestBody BillRequest request) {
        return BaseResp.success(billService.create(request));
    }

    @PutMapping("/{id:\\d+}")
    @SaCheckPermission("entry")
    public BaseResp<BillView> update(@PathVariable Long id, @Valid @RequestBody BillRequest request) {
        return BaseResp.success(billService.update(id, request));
    }

    @DeleteMapping("/{id:\\d+}")
    @SaCheckPermission("entry")
    public BaseResp<Void> delete(@PathVariable Long id) {
        billService.delete(id);
        return BaseResp.success(null);
    }

    @PostMapping("/{id:\\d+}/submit")
    @SaCheckPermission("entry")
    public BaseResp<BillView> submit(@PathVariable Long id) {
        return BaseResp.success(billService.submit(id));
    }

    @PostMapping("/{id:\\d+}/withdraw")
    @SaCheckPermission("entry")
    public BaseResp<BillView> withdraw(@PathVariable Long id) {
        return BaseResp.success(billService.withdraw(id));
    }

    @PostMapping("/{id:\\d+}/approve")
    @SaCheckPermission("review")
    public BaseResp<BillView> approve(@PathVariable Long id) {
        return BaseResp.success(billService.approve(id));
    }

    @PostMapping("/{id:\\d+}/reject")
    @SaCheckPermission("review")
    public BaseResp<BillView> reject(@PathVariable Long id, @RequestBody(required = false) @Valid RejectRequest request) {
        return BaseResp.success(billService.reject(id, request == null ? null : request.reason()));
    }

    @PostMapping("/{id:\\d+}/pay")
    @SaCheckPermission("pay")
    public BaseResp<BillView> pay(@PathVariable Long id) {
        return BaseResp.success(billService.pay(id));
    }

    @PostMapping("/{id:\\d+}/void")
    public BaseResp<BillView> voidBill(@PathVariable Long id) {
        return BaseResp.success(billService.voidBill(id));
    }

    @PostMapping("/{id:\\d+}/attachments")
    @SaCheckPermission("entry")
    @Transactional
    public BaseResp<AttachmentView> upload(@PathVariable Long id, @RequestParam("file") MultipartFile file) {
        billService.requireEditable(id);
        return BaseResp.success(attachmentService.store(id, file));
    }

    @PutMapping("/{id:\\d+}/attachments/{attachmentId:\\d+}/invoice")
    @SaCheckPermission("entry")
    public BaseResp<AttachmentView> invoice(@PathVariable Long id, @PathVariable Long attachmentId,
            @RequestBody java.util.Map<String, String> body) {
        billService.requireEditable(id);
        return BaseResp.success(attachmentService.setInvoice(id, attachmentId, body.get("invoiceNo")));
    }

    @GetMapping("/{id:\\d+}/attachments/{attachmentId:\\d+}")
    public ResponseEntity<Resource> download(@PathVariable Long id, @PathVariable Long attachmentId) {
        billService.requireReadable(id);
        BillAttachment attachment = attachmentService.requireOwned(id, attachmentId);
        Path path = attachmentService.resolve(attachment);
        ContentDisposition disposition = ContentDisposition.attachment()
                .filename(attachment.getOriginalName(), StandardCharsets.UTF_8)
                .build();
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(attachment.getContentType()))
                .header(HttpHeaders.CONTENT_DISPOSITION, disposition.toString())
                .body(new FileSystemResource(path));
    }

    @DeleteMapping("/{id:\\d+}/attachments/{attachmentId:\\d+}")
    @SaCheckPermission("entry")
    @Transactional
    public BaseResp<Void> deleteAttachment(@PathVariable Long id, @PathVariable Long attachmentId) {
        billService.requireEditable(id);
        attachmentService.delete(id, attachmentId);
        return BaseResp.success(null);
    }
}
