package com.mtfm.deadman.system.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.mtfm.deadman.common.exception.BusinessException;
import com.mtfm.deadman.common.page.PageResponse;
import com.mtfm.deadman.common.result.ResultCode;
import com.mtfm.deadman.common.enums.UserStatus;
import com.mtfm.deadman.system.domain.position.UserPositionOperations;
import com.mtfm.deadman.system.entity.SysDepartment;
import com.mtfm.deadman.system.mapper.SysUserPositionMapper;
import com.mtfm.deadman.system.models.params.audit.AdminChangePageQuery;
import com.mtfm.deadman.system.models.params.org.PositionPageQuery;
import com.mtfm.deadman.system.models.request.org.CreatePositionRequest;
import com.mtfm.deadman.system.models.request.org.UpdatePositionRequest;
import com.mtfm.deadman.system.entity.SysPosition;
import com.mtfm.deadman.system.models.response.audit.AdminChangeResponse;
import com.mtfm.deadman.system.models.response.org.PositionResponse;
import com.mtfm.deadman.system.models.request.org.BatchPositionStatusRequest;
import com.mtfm.deadman.system.util.CsvTexts;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;
import com.mtfm.deadman.system.support.SystemErrorCodes;
import com.mtfm.deadman.system.support.SystemMessages;

/**
 * 职位管理。
 */
@Service
@RequiredArgsConstructor
public class PositionAdminService {

    private final SysPositionService sysPositionService;
    private final SysDepartmentService sysDepartmentService;
    private final UserPositionOperations userPositionOperations;
    private final SysUserPositionMapper sysUserPositionMapper;
    private final AdminChangeLog adminChangeLog;

    /**
     * 查询职位列表。
     *
     * @param departmentId 可选；传入时返回该部门职位及全局职位
     * @return 职位列表
     */
    public List<PositionResponse> listPositions(Long departmentId) {
        List<SysPosition> positions = sysPositionService.listOrdered(departmentId);
        return toResponses(positions);
    }

    /**
     * 分页查询职位（含部门名称、在岗人数服务端拼接）。
     *
     * @param query 分页与筛选
     * @return 职位分页
     */
    public PageResponse<PositionResponse> pagePositions(PositionPageQuery query) {
        PositionPageQuery safe = query == null ? new PositionPageQuery() : query;
        Page<SysPosition> page = sysPositionService.page(safe);
        List<PositionResponse> records = toResponses(page.getRecords());
        return PageResponse.of(records, page.getTotal(), safe);
    }

    /**
     * 查询职位详情。
     *
     * @param positionId 职位 ID
     * @return 职位详情
     */
    public PositionResponse getPosition(Long positionId) {
        return toResponse(sysPositionService.requireById(positionId));
    }

    /**
     * 创建职位。
     *
     * @param request 创建请求
     * @return 新建职位详情
     */
    @Transactional(rollbackFor = Exception.class)
    public PositionResponse createPosition(CreatePositionRequest request) {
        if (sysPositionService.existsByCode(request.positionCode())) {
            throw SystemMessages.of(SystemErrorCodes.POSITION_CODE_EXISTS);
        }
        Long departmentId = Boolean.TRUE.equals(request.globalScope()) ? null : request.departmentId();
        if (departmentId != null) {
            sysDepartmentService.requireById(departmentId);
        }

        SysPosition position = SysPosition.builder()
                .departmentId(departmentId)
                .positionCode(request.positionCode())
                .positionName(request.positionName())
                .sortOrder(request.sortOrder() != null ? request.sortOrder() : 0)
                .status(request.status() != null ? request.status() : UserStatus.ACTIVE.getValue())
                .build();
        if (StringUtils.hasText(request.grade())) position.setGrade(request.grade().trim());
        if (request.capacity() != null) position.setCapacity(request.capacity());
        if (request.description() != null) position.setDescription(request.description());
        sysPositionService.insert(position);
        adminChangeLog.record(
                "position",
                position.getPositionName(),
                position.getPositionCode(),
                "create",
                List.of(new AdminChangeLog.Change("added", position.getPositionName())));
        return toResponse(position);
    }

    /**
     * 更新职位。
     *
     * @param positionId 职位 ID
     * @param request    更新请求
     * @return 更新后的职位详情
     */
    @Transactional(rollbackFor = Exception.class)
    public PositionResponse updatePosition(Long positionId, UpdatePositionRequest request) {
        SysPosition position = sysPositionService.requireById(positionId);

        if (request.capacity() != null && request.capacity() > 0
                && request.capacity() < userPositionOperations.countUsers(positionId)) {
            throw new com.mtfm.deadman.common.exception.BusinessException(
                    com.mtfm.deadman.common.result.ResultCode.BAD_REQUEST, "编制上限不得少于当前在岗人数");
        }

        Long nextDepartment = Boolean.TRUE.equals(request.globalScope()) ? null
                : request.departmentId() != null ? request.departmentId() : position.getDepartmentId();
        if (!java.util.Objects.equals(position.getDepartmentId(), nextDepartment)) {
            if (userPositionOperations.hasUsersInPosition(positionId)) {
                throw new com.mtfm.deadman.common.exception.BusinessException(
                        com.mtfm.deadman.common.result.ResultCode.BAD_REQUEST, "请先移除在岗成员再变更岗位归属");
            }
            if (nextDepartment != null) sysDepartmentService.requireById(nextDepartment);
            position.setDepartmentId(nextDepartment);
        }
        if (request.positionName() != null) {
            position.setPositionName(request.positionName());
        }
        if (request.sortOrder() != null) {
            position.setSortOrder(request.sortOrder());
        }
        if (request.status() != null) {
            position.setStatus(request.status());
        }

        if (request.grade() != null) {
            position.setGrade(StringUtils.hasText(request.grade()) ? request.grade().trim() : null);
        }
        if (request.capacity() != null) position.setCapacity(request.capacity());
        if (request.description() != null) position.setDescription(request.description());
        sysPositionService.update(position);
        adminChangeLog.record(
                "position",
                position.getPositionName(),
                position.getPositionCode(),
                "update",
                List.of(new AdminChangeLog.Change("changed", "职位资料已更新")));
        return toResponse(position);
    }

    /**
     * 删除职位（存在关联用户时不允许）。
     *
     * @param positionId 职位 ID
     */
    @Transactional(rollbackFor = Exception.class)
    public void deletePosition(Long positionId) {
        SysPosition position = sysPositionService.requireById(positionId);
        if (userPositionOperations.hasUsersInPosition(positionId)) {
            throw SystemMessages.of(SystemErrorCodes.POSITION_HAS_USERS);
        }
        sysPositionService.deleteById(positionId);
        adminChangeLog.record(
                "position",
                position.getPositionName(),
                position.getPositionCode(),
                "delete",
                List.of(new AdminChangeLog.Change("removed", position.getPositionName())));
    }

    /**
     * 查询指定职位的变更审计。
     *
     * @param positionId 职位 ID
     * @param query      分页与时间筛选
     * @return 审计分页
     */
    public PageResponse<AdminChangeResponse> pageAudit(Long positionId, AdminChangePageQuery query) {
        SysPosition position = sysPositionService.requireById(positionId);
        AdminChangePageQuery safe = query == null ? new AdminChangePageQuery() : query;
        safe.setResourceType("position");
        safe.setResourceCode(position.getPositionCode());
        return adminChangeLog.page(safe);
    }

    /**
     * 导出全部职位为 CSV。
     *
     * @return 带 UTF-8 BOM 的 CSV
     */
    public byte[] exportPositions() {
        StringBuilder csv = new StringBuilder();
        csv.append(CsvTexts.row(List.of(
                "positionCode", "positionName", "departmentId", "grade", "capacity", "status", "sortOrder",
                "description")));
        csv.append('\n');
        for (PositionResponse position : listPositions(null)) {
            csv.append(CsvTexts.row(List.of(
                    position.positionCode(),
                    position.positionName(),
                    position.departmentId() == null ? "" : String.valueOf(position.departmentId()),
                    position.grade(),
                    position.capacity() == null ? "" : String.valueOf(position.capacity()),
                    position.status() == null ? "" : String.valueOf(position.status()),
                    position.sortOrder() == null ? "" : String.valueOf(position.sortOrder()),
                    position.description())));
            csv.append('\n');
        }
        return CsvTexts.utf8Bom(csv.toString());
    }

    /**
     * 批量启用或停用职位。
     *
     * @param request 职位 ID 与目标状态
     */
    @Transactional(rollbackFor = Exception.class)
    public void batchUpdateStatus(BatchPositionStatusRequest request) {
        List<Long> ids = request.ids().stream().filter(Objects::nonNull).distinct().toList();
        if (ids.isEmpty()) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "请选择职位");
        }
        List<SysPosition> positions = sysPositionService.listByIds(ids);
        if (positions.size() != ids.size()) {
            throw SystemMessages.of(SystemErrorCodes.POSITION_NOT_FOUND);
        }
        int status = Boolean.TRUE.equals(request.enabled())
                ? UserStatus.ACTIVE.getValue()
                : UserStatus.DISABLED.getValue();
        sysPositionService.updateStatus(ids, status);
        String action = Boolean.TRUE.equals(request.enabled()) ? "enable" : "disable";
        for (SysPosition position : positions) {
            adminChangeLog.record(
                    "position",
                    position.getPositionName(),
                    position.getPositionCode(),
                    action,
                    List.of(new AdminChangeLog.Change(
                            "changed", Boolean.TRUE.equals(request.enabled()) ? "启用" : "停用")));
        }
    }

    private List<PositionResponse> toResponses(List<SysPosition> positions) {
        if (positions == null || positions.isEmpty()) {
            return List.of();
        }
        List<Long> positionIds = positions.stream().map(SysPosition::getId).toList();
        Map<Long, Long> memberCounts = sysUserPositionMapper.countUsersByPositionIds(positionIds).stream()
                .collect(Collectors.toMap(
                        SysUserPositionMapper.PositionUserCountRow::positionId,
                        SysUserPositionMapper.PositionUserCountRow::userCount,
                        (a, b) -> a));
        List<Long> deptIds = positions.stream()
                .map(SysPosition::getDepartmentId)
                .filter(Objects::nonNull)
                .distinct()
                .toList();
        Map<Long, String> deptNames = new HashMap<>();
        if (!deptIds.isEmpty()) {
            for (SysDepartment department : sysDepartmentService.listByIds(deptIds)) {
                deptNames.put(department.getId(), department.getDeptName());
            }
        }
        return positions.stream()
                .map(position -> toResponse(
                        position,
                        deptNames.get(position.getDepartmentId()),
                        memberCounts.getOrDefault(position.getId(), 0L)))
                .toList();
    }

    private PositionResponse toResponse(SysPosition position) {
        String departmentName = null;
        if (position.getDepartmentId() != null) {
            SysDepartment department = sysDepartmentService.findById(position.getDepartmentId());
            departmentName = department == null ? null : department.getDeptName();
        }
        return toResponse(position, departmentName, userPositionOperations.countUsers(position.getId()));
    }

    private PositionResponse toResponse(SysPosition position, String departmentName, long memberCount) {
        return new PositionResponse(
                position.getId(),
                position.getDepartmentId(),
                departmentName,
                position.getPositionCode(),
                position.getPositionName(),
                position.getSortOrder(),
                position.getStatus(),
                position.getCreateTime(),
                position.getUpdateTime(),
                memberCount,
                position.getGrade(),
                position.getCapacity(),
                position.getDescription());
    }
}
