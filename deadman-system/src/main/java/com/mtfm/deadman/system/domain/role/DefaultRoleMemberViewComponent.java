package com.mtfm.deadman.system.domain.role;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.mtfm.deadman.system.domain.department.DepartmentOperations;
import com.mtfm.deadman.system.domain.position.UserPositionOperations;
import com.mtfm.deadman.system.entity.SysUserRole;
import com.mtfm.deadman.system.entity.UserBase;
import com.mtfm.deadman.system.mapper.SysUserRoleMapper;
import com.mtfm.deadman.system.service.UserAdminViewAssembler;
import com.mtfm.deadman.system.service.UserBaseService;
import com.mtfm.deadman.system.models.response.org.OrgRefResponse;
import com.mtfm.deadman.system.models.response.role.RoleUserResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * {@link RoleMemberViewComponent} 的默认实现。
 */
@Component
@RequiredArgsConstructor
public class DefaultRoleMemberViewComponent implements RoleMemberViewComponent {

    private final RoleCrudService roleCrudService;
    private final SysUserRoleMapper sysUserRoleMapper;
    private final UserBaseService userBaseService;
    private final UserAdminViewAssembler userAdminViewAssembler;
    private final DepartmentOperations departmentOperations;
    private final UserPositionOperations userPositionOperations;

    @Override
    public List<RoleUserResponse> list(Long roleId) {
        roleCrudService.require(roleId);
        List<SysUserRole> links = sysUserRoleMapper.selectList(new LambdaQueryWrapper<SysUserRole>()
                .eq(SysUserRole::getRoleId, roleId)
                .orderByAsc(SysUserRole::getCreateTime)
                .orderByAsc(SysUserRole::getId));
        if (links.isEmpty()) {
            return List.of();
        }
        Map<Long, SysUserRole> uniqueByUser = new LinkedHashMap<>();
        for (SysUserRole link : links) {
            uniqueByUser.putIfAbsent(link.getUserId(), link);
        }
        List<Long> userIds = List.copyOf(uniqueByUser.keySet());
        Map<Long, UserBase> users = userBaseService.listByIds(userIds).stream()
                .collect(Collectors.toMap(UserBase::getId, user -> user, (a, b) -> a));
        Map<Long, String> usernames = userAdminViewAssembler.loadPrimaryUsernames(userIds);
        Map<Long, OrgRefResponse> primaryDepts = departmentOperations.loadPrimaryDepartmentRefsByUserIds(userIds);
        Map<Long, String> primaryPositions = userPositionOperations.loadPrimaryPositionNamesByUserIds(userIds);
        List<RoleUserResponse> result = new ArrayList<>(uniqueByUser.size());
        for (SysUserRole link : uniqueByUser.values()) {
            UserBase user = users.get(link.getUserId());
            if (user == null) {
                continue;
            }
            OrgRefResponse primaryDept = primaryDepts.get(user.getId());
            result.add(new RoleUserResponse(
                    user.getId(),
                    user.getUserCode(),
                    usernames.get(user.getId()),
                    user.getNickname(),
                    user.getAvatarFileId(),
                    primaryDept == null ? null : primaryDept.name(),
                    primaryPositions.get(user.getId()),
                    user.getStatus(),
                    link.getCreateTime()));
        }
        return result;
    }
}
