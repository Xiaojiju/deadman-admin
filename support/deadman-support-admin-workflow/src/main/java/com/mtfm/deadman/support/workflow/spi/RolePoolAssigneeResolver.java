package com.mtfm.deadman.support.workflow.spi;

import java.util.List;

import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.mtfm.deadman.common.exception.BusinessException;
import com.mtfm.deadman.extension.workflow.spi.AssigneeResolveContext;
import com.mtfm.deadman.extension.workflow.spi.AssigneeResolver;
import com.mtfm.deadman.extension.workflow.support.WorkflowErrorCodes;
import com.mtfm.deadman.extension.workflow.support.WorkflowStatuses;
import com.mtfm.deadman.system.entity.SysRole;
import com.mtfm.deadman.system.entity.SysUserRole;
import com.mtfm.deadman.system.mapper.SysRoleMapper;
import com.mtfm.deadman.system.mapper.SysUserRoleMapper;

import lombok.RequiredArgsConstructor;

/**
 * 角色池审批人解析：assigneeRef 为角色编码，返回该角色下用户 ID。
 */
@Component
@Order(200)
@RequiredArgsConstructor
public class RolePoolAssigneeResolver implements AssigneeResolver {

    private final SysRoleMapper sysRoleMapper;
    private final SysUserRoleMapper sysUserRoleMapper;

    /**
     * 仅支持 ROLE。
     *
     * @param assigneeType 类型
     * @return 是否支持
     */
    @Override
    public boolean supports(String assigneeType) {
        return WorkflowStatuses.ASSIGNEE_ROLE.equalsIgnoreCase(assigneeType);
    }

    /**
     * 按角色编码解析用户列表。
     *
     * @param assigneeType 类型
     * @param assigneeRef  角色编码
     * @param context      上下文
     * @return 用户 ID 列表
     */
    @Override
    public List<Long> resolve(String assigneeType, String assigneeRef, AssigneeResolveContext context) {
        if (!StringUtils.hasText(assigneeRef)) {
            throw new BusinessException(
                    WorkflowErrorCodes.WORKFLOW_ASSIGNEE_RESOLVE_FAILED,
                    "result.WORKFLOW_ASSIGNEE_RESOLVE_FAILED",
                    "无法解析审批人：角色编码为空",
                    "角色编码为空");
        }
        SysRole role = sysRoleMapper.selectOne(new LambdaQueryWrapper<SysRole>()
                .eq(SysRole::getRoleCode, assigneeRef.trim())
                .eq(SysRole::getStatus, 1)
                .last("LIMIT 1"));
        if (role == null) {
            throw new BusinessException(
                    WorkflowErrorCodes.WORKFLOW_ASSIGNEE_RESOLVE_FAILED,
                    "result.WORKFLOW_ASSIGNEE_RESOLVE_FAILED",
                    "无法解析审批人：角色不存在或已禁用",
                    "角色不存在或已禁用");
        }
        List<SysUserRole> links = sysUserRoleMapper.selectList(new LambdaQueryWrapper<SysUserRole>()
                .eq(SysUserRole::getRoleId, role.getId())
                .orderByAsc(SysUserRole::getCreateTime)
                .orderByAsc(SysUserRole::getId));
        List<Long> userIds = links.stream().map(SysUserRole::getUserId).distinct().toList();
        if (userIds.isEmpty()) {
            throw new BusinessException(
                    WorkflowErrorCodes.WORKFLOW_ASSIGNEE_RESOLVE_FAILED,
                    "result.WORKFLOW_ASSIGNEE_RESOLVE_FAILED",
                    "无法解析审批人：角色下无用户",
                    "角色下无用户");
        }
        return userIds;
    }
}
