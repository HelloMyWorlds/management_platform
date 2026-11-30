package com.example.managementplatform.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.example.managementplatform.entity.Bill;
import com.example.managementplatform.entity.Notice;
import com.example.managementplatform.entity.UserAccount;
import com.example.managementplatform.enums.NavPermission;
import com.example.managementplatform.mapper.NoticeMapper;
import com.example.managementplatform.mapper.RolePermissionMapper;
import com.example.managementplatform.mapper.UserMapper;
import com.example.managementplatform.support.AppTimes;
import java.util.List;
import org.springframework.stereotype.Service;

/** 提交、驳回、通过和支付时写站内通知。 */
@Service
public class NoticeService {

    private final NoticeMapper noticeMapper;
    private final UserMapper userMapper;
    private final RolePermissionMapper rolePermissionMapper;

    public NoticeService(NoticeMapper noticeMapper, UserMapper userMapper, RolePermissionMapper rolePermissionMapper) {
        this.noticeMapper = noticeMapper;
        this.userMapper = userMapper;
        this.rolePermissionMapper = rolePermissionMapper;
    }

    public void notifyReviewers(Bill bill) {
        List<Long> roleIds = rolePermissionMapper.selectRoleIdsByPerm(NavPermission.REVIEW.code());
        if (roleIds.isEmpty()) {
            return;
        }
        List<UserAccount> users = userMapper.selectList(new LambdaQueryWrapper<UserAccount>()
                .in(UserAccount::getRoleId, roleIds)
                .eq(UserAccount::getEnabled, true));
        for (UserAccount user : users) {
            if (user.getId().equals(bill.getUserId())) {
                continue;
            }
            add(user.getId(), bill, "SUBMIT", bill.getBillNo() + " 待审核");
        }
    }

    public void notifySubmitter(Bill bill, String kind, String title) {
        add(bill.getUserId(), bill, kind, title);
    }

    public void finish(Long billId, String kind) {
        noticeMapper.update(null, new LambdaUpdateWrapper<Notice>()
                .eq(Notice::getBillId, billId)
                .eq(Notice::getKind, kind)
                .isNull(Notice::getDoneAt)
                .set(Notice::getDoneAt, AppTimes.now()));
    }

    public List<Notice> mine(Long userId) {
        return noticeMapper.selectList(new LambdaQueryWrapper<Notice>()
                .eq(Notice::getUserId, userId)
                .orderByDesc(Notice::getId)
                .last("LIMIT 30"));
    }

    public void read(Long id, Long userId) {
        Notice notice = noticeMapper.selectById(id);
        if (notice == null || !notice.getUserId().equals(userId)) {
            return;
        }
        if (notice.getReadAt() == null) {
            notice.setReadAt(AppTimes.now());
            noticeMapper.updateById(notice);
        }
    }

    private void add(Long userId, Bill bill, String kind, String title) {
        Notice notice = new Notice();
        notice.setUserId(userId);
        notice.setBillId(bill.getId());
        notice.setKind(kind);
        notice.setTitle(title);
        notice.setCreatedAt(AppTimes.now());
        noticeMapper.insert(notice);
    }
}
