package com.example.managementplatform.auth;

import cn.dev33.satoken.exception.SaTokenException;
import cn.dev33.satoken.session.SaSession;
import cn.dev33.satoken.stp.StpUtil;
import java.util.Collection;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/** 角色或权限变化后清掉账号会话里的权限缓存。 */
public final class PermissionCache {

    private PermissionCache() {
    }

    public static void clear(Long userId) {
        if (userId == null) {
            return;
        }
        try {
            SaSession session = StpUtil.getSessionByLoginId(userId, false);
            if (session == null) {
                return;
            }
            session.delete(SaSession.PERMISSION_LIST);
            session.delete(SaSession.ROLE_LIST);
        } catch (SaTokenException ex) {
            // 该用户当前没有登录会话。
        }
    }

    /** 提交后再清缓存，避免并发请求在提交前重新缓存旧权限。 */
    public static void clearAfterCommit(Collection<Long> userIds) {
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                userIds.forEach(PermissionCache::clear);
            }
        });
    }
}
