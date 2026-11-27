package com.example.managementplatform.exception;

import com.example.managementplatform.bean.BaseResp;
import javax.servlet.RequestDispatcher;
import javax.servlet.http.HttpServletRequest;
import org.springframework.boot.web.servlet.error.ErrorController;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** 把 Spring 默认错误页改成统一 JSON。 */
@RestController
public class ApiErrorController implements ErrorController {

    @RequestMapping("/error")
    public ResponseEntity<BaseResp<Void>> error(HttpServletRequest request) {
        Object status = request.getAttribute(RequestDispatcher.ERROR_STATUS_CODE);
        int code = 500;
        if (status != null) {
            try {
                code = Integer.parseInt(status.toString());
            } catch (NumberFormatException ignored) {
                code = 500;
            }
        }
        String message = code == 404 ? "接口不存在" : "请求失败";
        return ResponseEntity.status(code).body(BaseResp.fail(code, message));
    }
}
