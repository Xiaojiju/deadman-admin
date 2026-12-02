package com.mtfm.deadman.notification.service;

import com.mtfm.deadman.common.exception.BusinessException;
import com.mtfm.deadman.common.result.ResultCode;
import com.mtfm.deadman.common.spi.UserAudienceBridge;
import com.mtfm.deadman.notification.models.request.SendNotificationRequest;
import com.mtfm.deadman.notification.enums.NotificationTargetType;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.util.CollectionUtils;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * 将发送目标解析为具体用户 ID 集合（经 {@link UserAudienceBridge}，不直接访问 system 表）。
 */
@Component
@RequiredArgsConstructor
public class NotificationTargetResolver {

    private final UserAudienceBridge userAudienceBridge;

    /**
     * 解析发送目标对应的活跃用户 ID。
     *
     * @param request 发送请求
     * @return 去重后的用户 ID
     */
    public Set<Long> resolveUserIds(SendNotificationRequest request) {
        NotificationTargetType targetType = NotificationTargetType.fromValue(request.targetType());
        return switch (targetType) {
            case USER -> resolveByUsers(request.userIds());
            case DEPARTMENT -> resolveByDepartments(request.departmentIds());
            case POSITION -> resolveByPositions(request.positionIds());
            case ALL -> resolveAllActiveUsers();
        };
    }

    private Set<Long> resolveByUsers(List<Long> userIds) {
        if (CollectionUtils.isEmpty(userIds)) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "定向发送需指定用户");
        }
        List<Long> active = userAudienceBridge.findActiveUserIds(userIds);
        if (active.isEmpty()) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "未找到有效的目标用户");
        }
        return new LinkedHashSet<>(active);
    }

    private Set<Long> resolveByDepartments(List<Long> departmentIds) {
        if (CollectionUtils.isEmpty(departmentIds)) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "按部门发送需指定部门");
        }
        if (!userAudienceBridge.allDepartmentsExist(departmentIds)) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "部门不存在或已删除");
        }
        List<Long> userIds = userAudienceBridge.findActiveUserIdsByDepartmentIds(departmentIds);
        if (userIds.isEmpty()) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "部门下无有效用户");
        }
        return new LinkedHashSet<>(userIds);
    }

    private Set<Long> resolveByPositions(List<Long> positionIds) {
        if (CollectionUtils.isEmpty(positionIds)) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "按职位发送需指定职位");
        }
        if (!userAudienceBridge.allPositionsExist(positionIds)) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "职位不存在或已删除");
        }
        List<Long> userIds = userAudienceBridge.findActiveUserIdsByPositionIds(positionIds);
        if (userIds.isEmpty()) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "职位下无有效用户");
        }
        return new LinkedHashSet<>(userIds);
    }

    private Set<Long> resolveAllActiveUsers() {
        List<Long> userIds = userAudienceBridge.findAllActiveUserIds();
        if (userIds.isEmpty()) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "当前无有效用户可发送");
        }
        return new LinkedHashSet<>(userIds);
    }
}
