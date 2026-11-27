package com.example.managementplatform.exception;

import cn.dev33.satoken.exception.NotLoginException;
import cn.dev33.satoken.exception.NotPermissionException;
import com.example.managementplatform.bean.BaseResp;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.multipart.MaxUploadSizeExceededException;

/** 把异常转成统一的 JSON 响应。 */
@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(BusinessException.class)
    public ResponseEntity<BaseResp<Void>> business(BusinessException ex) {
        return ResponseEntity.status(ex.getStatus()).body(BaseResp.fail(ex.getStatus(), ex.getMessage()));
    }

    @ExceptionHandler(NotLoginException.class)
    public ResponseEntity<BaseResp<Void>> notLogin(NotLoginException ex) {
        return ResponseEntity.status(401).body(BaseResp.fail(401, "请先登录"));
    }

    @ExceptionHandler(NotPermissionException.class)
    public ResponseEntity<BaseResp<Void>> forbidden(NotPermissionException ex) {
        return ResponseEntity.status(403).body(BaseResp.fail(403, "没有权限"));
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<BaseResp<Void>> invalid(MethodArgumentNotValidException ex) {
        FieldError fieldError = ex.getBindingResult().getFieldError();
        String message = fieldError == null ? "参数不正确" : fieldError.getDefaultMessage();
        return ResponseEntity.badRequest().body(BaseResp.fail(400, message));
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<BaseResp<Void>> unreadable(HttpMessageNotReadableException ex) {
        return ResponseEntity.badRequest().body(BaseResp.fail(400, "请求格式不正确"));
    }

    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public ResponseEntity<BaseResp<Void>> tooLarge(MaxUploadSizeExceededException ex) {
        return ResponseEntity.badRequest().body(BaseResp.fail(400, "文件不能超过 10MB"));
    }
}
