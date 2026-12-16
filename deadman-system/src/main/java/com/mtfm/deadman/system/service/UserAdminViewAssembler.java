package com.mtfm.deadman.system.service;

import com.mtfm.deadman.system.domain.department.DepartmentOperations;
import com.mtfm.deadman.system.domain.position.UserPositionOperations;
import com.mtfm.deadman.system.entity.UserBase;
import com.mtfm.deadman.system.mapper.SysUserRoleMapper;
import com.mtfm.deadman.system.models.response.org.OrgRefResponse;
import com.mtfm.deadman.system.models.response.org.UserPositionBindingResponse;
import com.mtfm.deadman.system.models.response.user.UserAdminDetailResponse;
import com.mtfm.deadman.system.models.response.user.UserAdminSummaryResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 管理端用户 VO 组装：账号、角色、组织等读模型聚合。
 */
@Component
@RequiredArgsConstructor
public class UserAdminViewAssembler {

    private final UserAccountService userAccountService;
    private final SysUserRoleMapper sysUserRoleMapper;
    private final DepartmentOperations departmentOperations;
    private final UserPositionOperations userPositionOperations;

    /**
     * 批量组装用户列表摘要 VO。
     *
     * @param users 用户基础信息列表
     * @return 摘要 VO 列表
     */
    public List<UserAdminSummaryResponse> assembleSummaries(List<UserBase> users) {
        if (users == null || users.isEmpty()) {
            return List.of();
        }
        List<Long> userIds = users.stream().map(UserBase::getId).toList();
        Map<Long, String> usernames = loadPrimaryUsernames(userIds);
        Map<Long, String> phones = userAccountService.loadPhonesByUserIds(userIds);
        Map<Long, List<OrgRefResponse>> rolesMap = loadRolesByUserIds(userIds);
        Map<Long, OrgRefResponse> primaryDepartments = departmentOperations.loadPrimaryDepartmentRefsByUserIds(userIds);
        Map<Long, List<OrgRefResponse>> departmentsMap = departmentOperations.loadDepartmentRefsByUserIds(userIds);
        Map<Long, List<UserPositionBindingResponse>> positionBindingsMap =
                userPositionOperations.loadPositionBindingsByUserIds(userIds);

        return users.stream()
                .map(user -> toSummary(
                        user,
                        usernames.get(user.getId()),
                        phones.get(user.getId()),
                        primaryDepartments.get(user.getId()),
                        departmentsMap.getOrDefault(user.getId(), List.of()),
                        positionBindingsMap.getOrDefault(user.getId(), List.of()),
                        rolesMap.getOrDefault(user.getId(), List.of())))
                .toList();
    }

    /**
     * 批量加载主登录用户名（USERNAME 类型账号）。
     *
     * @param userIds 用户 ID 列表
     * @return 用户 ID 到用户名的映射
     */
    public Map<Long, String> loadPrimaryUsernames(List<Long> userIds) {
        if (userIds.isEmpty()) {
            return Collections.emptyMap();
        }
        return userAccountService.loadUsernamesByUserIds(userIds);
    }

    /**
     * 批量加载用户角色引用（id/编码/名称），一次查询完成服务端拼接。
     *
     * @param userIds 用户 ID 列表
     * @return 用户 ID 到角色引用列表的映射
     */
    public Map<Long, List<OrgRefResponse>> loadRolesByUserIds(List<Long> userIds) {
        if (userIds.isEmpty()) {
            return Collections.emptyMap();
        }
        Map<Long, List<OrgRefResponse>> result = new HashMap<>();
        for (SysUserRoleMapper.UserRoleRow row : sysUserRoleMapper.selectRolesByUserIds(userIds)) {
            result.computeIfAbsent(row.userId(), ignored -> new ArrayList<>())
                    .add(new OrgRefResponse(row.roleId(), row.roleCode(), row.roleName()));
        }
        result.replaceAll((userId, roles) -> roles.stream()
                .sorted(Comparator.comparing(OrgRefResponse::code, Comparator.nullsLast(String::compareTo)))
                .toList());
        return result;
    }

    /**
     * 批量加载用户角色编码。
     *
     * @param userIds 用户 ID 列表
     * @return 用户 ID 到角色编码列表的映射
     */
    public Map<Long, List<String>> loadRoleCodesByUserIds(List<Long> userIds) {
        Map<Long, List<String>> result = new HashMap<>();
        loadRolesByUserIds(userIds).forEach((userId, roles) ->
                result.put(userId, roles.stream().map(OrgRefResponse::code).toList()));
        return result;
    }

    /**
     * 组装用户列表摘要 VO。
     *
     * @param user              用户基础信息
     * @param username          主登录用户名
     * @param phone             手机号
     * @param primaryDepartment 主部门
     * @param departments       所属部门
     * @param positionBindings  职位绑定
     * @param roles             角色引用
     * @return 列表摘要
     */
    public UserAdminSummaryResponse toSummary(
            UserBase user,
            String username,
            String phone,
            OrgRefResponse primaryDepartment,
            List<OrgRefResponse> departments,
            List<UserPositionBindingResponse> positionBindings,
            List<OrgRefResponse> roles) {
        List<OrgRefResponse> roleRefs = roles == null ? List.of() : roles;
        return new UserAdminSummaryResponse(
                user.getId(),
                user.getUserCode(),
                username,
                user.getNickname(),
                user.getAvatarFileId(),
                phone,
                primaryDepartment,
                departments,
                positionBindings,
                user.getStatus(),
                roleRefs,
                roleRefs.stream().map(OrgRefResponse::code).toList(),
                user.getCreateTime(),
                user.getLastLoginTime(),
                user.getLastLoginIp());
    }

    /**
     * 组装用户详情 VO。
     *
     * @param user 用户基础信息
     * @return 用户详情
     */
    public UserAdminDetailResponse toDetail(UserBase user) {
        List<Long> userIds = List.of(user.getId());
        String username = loadPrimaryUsernames(userIds).get(user.getId());
        String phone = userAccountService.findPhoneByUserId(user.getId());
        List<OrgRefResponse> roles = loadRolesByUserIds(userIds).getOrDefault(user.getId(), List.of());
        return new UserAdminDetailResponse(
                user.getId(),
                user.getUserCode(),
                username,
                user.getNickname(),
                user.getAvatarFileId(),
                phone,
                departmentOperations.loadPrimaryDepartmentRef(user.getId()),
                departmentOperations.loadDepartmentRefsByUserId(user.getId()),
                userPositionOperations.loadPositionBindingsByUserId(user.getId()),
                user.getStatus(),
                roles,
                roles.stream().map(OrgRefResponse::code).toList(),
                user.getCreateTime(),
                user.getUpdateTime(),
                user.getLastLoginTime(),
                user.getLastLoginIp());
    }
}
