package com.mtfm.deadman.system.bridge;

import com.mtfm.deadman.common.spi.UserDisplayBridge;
import com.mtfm.deadman.common.spi.UserDisplaySummary;
import com.mtfm.deadman.system.domain.department.DepartmentOperations;
import com.mtfm.deadman.system.domain.position.UserPositionOperations;
import com.mtfm.deadman.system.entity.UserBase;
import com.mtfm.deadman.system.service.UserAccountService;
import com.mtfm.deadman.system.service.UserBaseService;
import com.mtfm.deadman.system.models.response.org.OrgRefResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.util.CollectionUtils;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * 用户展示摘要的 system 侧实现：批量组装编码、昵称、登录名、主部门与主职位。
 */
@Component
@RequiredArgsConstructor
public class SystemUserDisplayBridge implements UserDisplayBridge {

    private final UserBaseService userBaseService;
    private final UserAccountService userAccountService;
    private final DepartmentOperations departmentOperations;
    private final UserPositionOperations userPositionOperations;

    /**
     * {@inheritDoc}
     */
    @Override
    public Map<Long, UserDisplaySummary> findSummariesByIds(Collection<Long> userIds) {
        if (CollectionUtils.isEmpty(userIds)) {
            return Collections.emptyMap();
        }
        List<Long> distinctIds = new ArrayList<>(new LinkedHashSet<>(userIds.stream()
                .filter(Objects::nonNull)
                .toList()));
        if (distinctIds.isEmpty()) {
            return Collections.emptyMap();
        }
        List<UserBase> users = userBaseService.listByIds(distinctIds);
        if (users.isEmpty()) {
            return Collections.emptyMap();
        }
        List<Long> foundIds = users.stream().map(UserBase::getId).toList();
        Map<Long, String> usernames = userAccountService.loadUsernamesByUserIds(foundIds);
        Map<Long, OrgRefResponse> primaryDepartments = departmentOperations.loadPrimaryDepartmentRefsByUserIds(foundIds);
        Map<Long, String> primaryPositions = userPositionOperations.loadPrimaryPositionNamesByUserIds(foundIds);

        Map<Long, UserDisplaySummary> result = new LinkedHashMap<>();
        for (UserBase user : users) {
            OrgRefResponse dept = primaryDepartments.get(user.getId());
            result.put(user.getId(), new UserDisplaySummary(
                    user.getId(),
                    user.getUserCode(),
                    user.getNickname(),
                    usernames.get(user.getId()),
                    user.getAvatarFileId(),
                    dept == null ? null : dept.name(),
                    primaryPositions.get(user.getId())));
        }
        return result;
    }
}
