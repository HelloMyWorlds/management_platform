package com.example.managementplatform.config;

import cn.dev33.satoken.interceptor.SaInterceptor;
import cn.dev33.satoken.router.SaRouter;
import cn.dev33.satoken.stp.StpUtil;
import com.example.managementplatform.exception.BusinessException;
import com.example.managementplatform.mapper.UserMapper;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.CorsRegistry;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/** 登录校验和本地前端跨域。 */
@Configuration
public class SaTokenConfig implements WebMvcConfigurer {

    private final UserMapper userMapper;

    public SaTokenConfig(UserMapper userMapper) {
        this.userMapper = userMapper;
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(new SaInterceptor(handle -> SaRouter.match("/api/**")
                .notMatch("/api/auth/login", "/api/auth/register", "/api/health")
                .notMatchMethod("OPTIONS")
                .check(r -> checkActiveAccount()))).addPathPatterns("/**");
    }

    private void checkActiveAccount() {
        long userId = StpUtil.getLoginIdAsLong();
        if (!Boolean.TRUE.equals(userMapper.selectEnabled(userId))) {
            throw new BusinessException(401, "登录已失效，请联系管理员");
        }
    }

    @Override
    public void addCorsMappings(CorsRegistry registry) {
        registry.addMapping("/api/**")
                .allowedOrigins("http://127.0.0.1:11126", "http://localhost:11126")
                .allowedMethods("GET", "POST", "PUT", "DELETE", "OPTIONS")
                .allowedHeaders("*")
                .exposedHeaders("Content-Disposition");
    }
}
