package com.example.managementplatform.controller;

import com.example.managementplatform.bean.BaseResp;
import com.example.managementplatform.dto.AuthModels.LoginRequest;
import com.example.managementplatform.dto.AuthModels.LoginResult;
import com.example.managementplatform.dto.AuthModels.RegisterRequest;
import com.example.managementplatform.dto.AuthModels.UserProfile;
import com.example.managementplatform.service.AuthService;
import javax.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** 注册、登录和当前登录人。 */
@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    @PostMapping("/register")
    public BaseResp<Void> register(@Valid @RequestBody RegisterRequest request) {
        authService.register(request);
        return BaseResp.success(null);
    }

    @PostMapping("/login")
    public BaseResp<LoginResult> login(@Valid @RequestBody LoginRequest request) {
        return BaseResp.success(authService.login(request));
    }

    @PostMapping("/logout")
    public BaseResp<Void> logout() {
        authService.logout();
        return BaseResp.success(null);
    }

    @GetMapping("/me")
    public BaseResp<UserProfile> me() {
        return BaseResp.success(authService.currentProfile());
    }
}
