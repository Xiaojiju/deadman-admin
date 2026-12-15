package com.mtfm.deadman.support.workflow.spi;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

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
import lombok.extern.slf4j.Slf4j;

/**
 * 部门主管审批人解析：优先读表单 {@code __starterDepartmentId}，
 * 否则按发起人主部门（无主部门则取首个部门）解析 managerUserId，
 * 若本级未设主管则沿 parent 向上查找。
 * <p>找不到主管时返回空列表，由办理工厂/节点处理器按「自动跳过」处理。
 * <p>assigneeRef 约定：空或 {@code STARTER} 表示以发起人为锚点。
 */
@Slf4j
@Component
@Order(210)
@RequiredArgsConstructor
public class DeptManagerAssigneeResolver implements AssigneeResolver {

    private static final Pattern STARTER_DEPT_PATTERN = Pattern.compile(
            "\"" + WorkflowStatuses.FORM_STARTER_DEPARTMENT_ID + "\"\\s*:\\s*\"?(\\d+)\"?");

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
     * 解析发起人所属部门主管；无主管时返回空列表。
     *
     * @param assigneeType 类型
     * @param assigneeRef  锚点：STARTER（可空）
     * @param context      上下文
     * @return 主管用户 ID；未配置时为空列表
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
        Long deptId = resolveAnchorDeptId(context);
        if (deptId == null) {
            log.info(
                    "MANAGER 自动跳过：发起人未绑定部门 starterUserId={}, node={}",
                    context.starterUserId(),
                    context.nodeCode());
            return List.of();
        }
        Long managerId = findManagerAlongAncestors(deptId);
        if (managerId == null) {
            log.info(
                    "MANAGER 自动跳过：部门及上级均未配置主管 deptId={}, node={}",
                    deptId,
                    context.nodeCode());
            return List.of();
        }
        return List.of(managerId);
    }

    /**
     * 优先表单发起部门，其次主部门，再次首个所属部门。
     */
    private Long resolveAnchorDeptId(AssigneeResolveContext context) {
        Long fromForm = readStarterDepartmentId(context.formJson());
        if (fromForm != null) {
            return fromForm;
        }
        if (context.vars() != null) {
            Object form = context.vars().get("form");
            if (form instanceof Map<?, ?> formMap) {
                Object raw = formMap.get(WorkflowStatuses.FORM_STARTER_DEPARTMENT_ID);
                Long parsed = toLong(raw);
                if (parsed != null) {
                    return parsed;
                }
            }
        }
        Long primary = userDepartmentMapper.selectPrimaryDeptIdByUserId(context.starterUserId());
        if (primary != null) {
            return primary;
        }
        List<Long> deptIds = userDepartmentMapper.selectDeptIdsByUserId(context.starterUserId());
        if (deptIds == null || deptIds.isEmpty()) {
            return null;
        }
        return deptIds.getFirst();
    }

    private Long readStarterDepartmentId(String formJson) {
        if (!StringUtils.hasText(formJson)) {
            return null;
        }
        Matcher matcher = STARTER_DEPT_PATTERN.matcher(formJson);
        if (!matcher.find()) {
            return null;
        }
        return toLong(matcher.group(1));
    }

    private static Long toLong(Object raw) {
        if (raw == null) {
            return null;
        }
        if (raw instanceof Number number) {
            long value = number.longValue();
            return value > 0 ? value : null;
        }
        String text = String.valueOf(raw).trim();
        if (!StringUtils.hasText(text) || !text.chars().allMatch(Character::isDigit)) {
            return null;
        }
        try {
            long value = Long.parseLong(text);
            return value > 0 ? value : null;
        } catch (NumberFormatException ex) {
            return null;
        }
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
