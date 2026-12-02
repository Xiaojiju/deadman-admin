package com.mtfm.deadman.support.workflow.spi;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import com.mtfm.deadman.common.exception.BusinessException;
import com.mtfm.deadman.extension.workflow.spi.AssigneeResolveContext;
import com.mtfm.deadman.extension.workflow.spi.AssigneeResolver;
import com.mtfm.deadman.extension.workflow.support.WorkflowErrorCodes;
import com.mtfm.deadman.extension.workflow.support.WorkflowStatuses;
import com.mtfm.deadman.system.entity.SysDepartment;
import com.mtfm.deadman.system.mapper.SysDepartmentMapper;
import com.mtfm.deadman.system.mapper.SysUserDepartmentMapper;

import lombok.RequiredArgsConstructor;

/**
 * 部门主管审批人解析：按发起人主部门（无主部门则取首个部门）解析 managerUserId，
 * 若本级未设主管则沿 parent 向上查找。
 * <p>assigneeRef 约定：空或 {@code STARTER} 表示以发起人为锚点。
 */
@Component
@Order(210)
@RequiredArgsConstructor
public class DeptManagerAssigneeResolver implements AssigneeResolver {

    private final SysUserDepartmentMapper userDepartmentMapper;
    private final SysDepartmentMapper departmentMapper;

    /**
     * 仅支持 MANAGER。
     *
     * @param assigneeType 类型
     * @return 是否支持
     */
    @Override
    public boolean supports(String assigneeType) {
        return WorkflowStatuses.ASSIGNEE_MANAGER.equalsIgnoreCase(assigneeType);
    }

    /**
     * 解析发起人所属部门主管。
     *
     * @param assigneeType 类型
     * @param assigneeRef  锚点：STARTER（可空）
     * @param context      上下文
     * @return 主管用户 ID 单元素列表
     */
    @Override
    public List<Long> resolve(String assigneeType, String assigneeRef, AssigneeResolveContext context) {
        String ref = StringUtils.hasText(assigneeRef)
                ? assigneeRef.trim().toUpperCase()
                : WorkflowStatuses.MANAGER_REF_STARTER;
        if (!WorkflowStatuses.MANAGER_REF_STARTER.equals(ref)) {
            throw new BusinessException(
                    WorkflowErrorCodes.WORKFLOW_ASSIGNEE_RESOLVE_FAILED,
                    "result.WORKFLOW_ASSIGNEE_RESOLVE_FAILED",
                    "无法解析审批人：MANAGER 仅支持 STARTER 锚点",
                    "MANAGER 仅支持 STARTER");
        }
        if (context == null || context.starterUserId() == null) {
            throw new BusinessException(
                    WorkflowErrorCodes.WORKFLOW_ASSIGNEE_RESOLVE_FAILED,
                    "result.WORKFLOW_ASSIGNEE_RESOLVE_FAILED",
                    "无法解析审批人：缺少发起人",
                    "缺少发起人");
        }
        Long deptId = resolveAnchorDeptId(context.starterUserId());
        if (deptId == null) {
            throw new BusinessException(
                    WorkflowErrorCodes.WORKFLOW_ASSIGNEE_RESOLVE_FAILED,
                    "result.WORKFLOW_ASSIGNEE_RESOLVE_FAILED",
                    "无法解析审批人：发起人未绑定部门",
                    "发起人未绑定部门");
        }
        Long managerId = findManagerAlongAncestors(deptId);
        if (managerId == null) {
            throw new BusinessException(
                    WorkflowErrorCodes.WORKFLOW_ASSIGNEE_RESOLVE_FAILED,
                    "result.WORKFLOW_ASSIGNEE_RESOLVE_FAILED",
                    "无法解析审批人：部门及上级均未配置主管",
                    "部门未配置主管");
        }
        return List.of(managerId);
    }

    private Long resolveAnchorDeptId(Long starterUserId) {
        Long primary = userDepartmentMapper.selectPrimaryDeptIdByUserId(starterUserId);
        if (primary != null) {
            return primary;
        }
        List<Long> deptIds = userDepartmentMapper.selectDeptIdsByUserId(starterUserId);
        if (deptIds == null || deptIds.isEmpty()) {
            return null;
        }
        return deptIds.getFirst();
    }

    /**
     * 从当前部门沿 parent_id 向上找第一个有主管的部门（防环）。
     */
    private Long findManagerAlongAncestors(Long startDeptId) {
        Long cursor = startDeptId;
        Set<Long> visited = new HashSet<>();
        while (cursor != null && visited.add(cursor)) {
            SysDepartment dept = departmentMapper.selectById(cursor);
            if (dept == null || dept.getStatus() != null && dept.getStatus() == 0) {
                break;
            }
            if (dept.getManagerUserId() != null && dept.getManagerUserId() > 0) {
                return dept.getManagerUserId();
            }
            cursor = dept.getParentId();
        }
        return null;
    }
}
