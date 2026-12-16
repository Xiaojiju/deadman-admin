package com.mtfm.deadman.system.service;

import com.mtfm.deadman.common.enums.UserStatus;
import com.mtfm.deadman.common.exception.BusinessException;
import com.mtfm.deadman.common.result.ResultCode;
import com.mtfm.deadman.system.domain.department.DepartmentOperations;
import com.mtfm.deadman.system.domain.department.DepartmentValidator;
import com.mtfm.deadman.system.domain.position.UserPositionOperations;
import com.mtfm.deadman.system.models.request.org.CreateDepartmentRequest;
import com.mtfm.deadman.system.models.request.org.DepartmentDetails;
import com.mtfm.deadman.system.models.request.org.UpdateDepartmentRequest;
import com.mtfm.deadman.system.entity.SysDepartment;
import com.mtfm.deadman.system.entity.UserBase;
import com.mtfm.deadman.system.mapper.SysPositionMapper;
import com.mtfm.deadman.system.support.SystemErrorCodes;
import com.mtfm.deadman.system.support.SystemMessages;
import com.mtfm.deadman.system.models.response.org.DepartmentTreeResponse;
import com.mtfm.deadman.system.models.response.org.DepartmentResponse;
import com.mtfm.deadman.system.models.response.org.OrgRefResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 部门管理。
 */
@Service
@RequiredArgsConstructor
public class DepartmentAdminService {

    private final SysDepartmentService sysDepartmentService;
    private final DepartmentOperations departmentOperations;
    private final AdminChangeLog changeLog;
    private final DepartmentValidator departmentValidator;
    private final UserBaseService userBaseService;
    private final SysPositionMapper sysPositionMapper;
    private final UserPositionOperations userPositionOperations;

    /**
     * 查询全部部门（扁平列表）。
     *
     * @return 部门列表
     */
    public List<DepartmentResponse> listDepartments() {
        List<SysDepartment> departments = sysDepartmentService.listOrdered();
        Map<Long, UserBase> managers = loadManagers(departments);
        Map<Long, String> managerJobTitles = loadManagerJobTitles(managers.keySet().stream().toList());
        Map<Long, Integer> positionCounts = loadPositionCounts();
        return departments.stream()
                .map(item -> {
                    Long managerId = item.getManagerUserId();
                    UserBase manager = managerId == null ? null : managers.get(managerId);
                    String jobTitle = managerId == null ? null : managerJobTitles.get(managerId);
                    return toResponse(
                            item, manager, jobTitle, positionCounts.getOrDefault(item.getId(), 0));
                })
                .toList();
    }

    /**
     * 查询部门树。
     *
     * @return 根部门及下级嵌套树
     */
    public List<DepartmentTreeResponse> listDepartmentTree() {
        List<SysDepartment> all = sysDepartmentService.listOrdered();
        Map<Long, List<SysDepartment>> childrenMap = all.stream()
                .collect(Collectors.groupingBy(d -> d.getParentId() == null ? 0L : d.getParentId()));
        return buildTree(childrenMap, 0L);
    }

    /**
     * 查询部门详情。
     *
     * @param departmentId 部门 ID
     * @return 部门详情
     */
    public DepartmentResponse getDepartment(Long departmentId) {
        return toResponse(sysDepartmentService.requireById(departmentId));
    }

    /**
     * 创建部门。
     *
     * @param request 创建请求
     * @return 新建部门详情
     */
    @Transactional(rollbackFor = Exception.class)
    public DepartmentResponse createDepartment(CreateDepartmentRequest request) {
        if (sysDepartmentService.existsByCode(request.deptCode())) {
            throw SystemMessages.of(SystemErrorCodes.DEPARTMENT_CODE_EXISTS);
        }
        if (request.parentId() != null) {
            sysDepartmentService.requireById(request.parentId());
        }

        SysDepartment department = SysDepartment.builder()
                .parentId(request.parentId())
                .deptCode(request.deptCode())
                .deptName(request.deptName())
                .sortOrder(request.sortOrder() != null ? request.sortOrder() : 0)
                .status(request.status() != null ? request.status() : UserStatus.ACTIVE.getValue())
                .build();
        applyProfile(
                department,
                request.details(),
                request.managerUserId(),
                request.phone(),
                request.description(),
                request.capacity());
        sysDepartmentService.insert(department);
        addGroupLeader(department);
        return toResponse(department);
    }

    /**
     * 更新部门。
     *
     * @param departmentId 部门 ID
     * @param request      更新请求
     * @return 更新后的部门详情
     */
    @Transactional(rollbackFor = Exception.class)
    public DepartmentResponse updateDepartment(Long departmentId, UpdateDepartmentRequest request) {
        SysDepartment department = sysDepartmentService.requireById(departmentId);

        if (request.parentId() != null) {
            if (request.parentId().equals(departmentId)) {
                throw new BusinessException(ResultCode.BAD_REQUEST, "上级部门不能为自身");
            }
            sysDepartmentService.requireById(request.parentId());
            assertNoCycle(departmentId, request.parentId());
            if ("group".equals(department.getKind()) && !request.parentId().equals(department.getParentId())) {
                SysDepartment oldParent = department.getParentId() == null ? null
                        : sysDepartmentService.findById(department.getParentId());
                var newParent = sysDepartmentService.requireById(request.parentId());
                changeLog.record(
                        "department",
                        department.getDeptName(),
                        department.getDeptCode(),
                        "划转业务组",
                        List.of(
                                new AdminChangeLog.Change(
                                        "removed", oldParent == null ? "—" : oldParent.getDeptName()),
                                new AdminChangeLog.Change("added", newParent.getDeptName())));
            }
            department.setParentId(request.parentId());
        }
        if (request.deptName() != null) {
            department.setDeptName(request.deptName());
        }
        if (request.sortOrder() != null) {
            department.setSortOrder(request.sortOrder());
        }
        if (request.status() != null) {
            department.setStatus(request.status());
        }

        applyProfile(
                department,
                request.details(),
                request.managerUserId(),
                request.phone(),
                request.description(),
                request.capacity());
        sysDepartmentService.update(department);
        addGroupLeader(department);
        return toResponse(department);
    }

    /**
     * 删除部门（存在子部门或关联用户时不允许）。
     *
     * @param departmentId 部门 ID
     */
    @Transactional(rollbackFor = Exception.class)
    public void deleteDepartment(Long departmentId) {
        sysDepartmentService.requireById(departmentId);
        long childCount = sysDepartmentService.countChildren(departmentId);
        if (childCount > 0) {
            throw SystemMessages.of(SystemErrorCodes.DEPARTMENT_HAS_CHILDREN);
        }
        if (departmentOperations.hasUsersInDepartment(departmentId)) {
            throw SystemMessages.of(SystemErrorCodes.DEPARTMENT_HAS_USERS);
        }
        sysDepartmentService.deleteById(departmentId);
    }

    private List<DepartmentTreeResponse> buildTree(Map<Long, List<SysDepartment>> childrenMap, Long parentKey) {
        List<SysDepartment> children = childrenMap.getOrDefault(parentKey, List.of());
        return children.stream()
                .sorted(Comparator.comparing((SysDepartment dept) -> dept.getSortOrder())
                        .thenComparing(dept -> dept.getDeptCode()))
                .map(dept -> new DepartmentTreeResponse(
                        dept.getId(),
                        dept.getParentId(),
                        dept.getDeptCode(),
                        dept.getDeptName(),
                        dept.getSortOrder(),
                        dept.getStatus(),
                        buildTree(childrenMap, dept.getId())))
                .toList();
    }

    private void assertNoCycle(Long departmentId, Long newParentId) {
        Long cursor = newParentId;
        List<Long> visited = new ArrayList<>();
        while (cursor != null) {
            if (cursor.equals(departmentId)) {
                throw new BusinessException(ResultCode.BAD_REQUEST, "上级部门不能形成环");
            }
            if (visited.contains(cursor)) {
                break;
            }
            visited.add(cursor);
            SysDepartment parent = sysDepartmentService.findById(cursor);
            cursor = parent == null ? null : parent.getParentId();
        }
    }

    private void applyProfile(
            SysDepartment department,
            DepartmentDetails details,
            Long managerUserId,
            String phone,
            String description,
            Integer capacity) {
        if (details != null) {
            applyDetails(department, details);
        }
        // 顶层扁平字段覆盖 details，方便管理端表单直接提交。
        if (managerUserId != null) {
            department.setManagerUserId(resolveManagerUserId(managerUserId));
        }
        if (phone != null) {
            department.setPhone(phone.isBlank() ? null : phone.trim());
        }
        if (description != null) {
            department.setDescription(description);
        }
        if (capacity != null) {
            department.setCapacity(capacity);
        }
    }

    private void applyDetails(SysDepartment department, DepartmentDetails details) {
        if ("group".equals(details.kind()) && department.getParentId() == null) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "业务组必须归属一个部门");
        }
        if (details.kind() != null) {
            department.setKind(details.kind());
        }
        if (details.category() != null) {
            department.setCategory(details.category());
        }
        if (details.alias() != null) {
            department.setAlias(details.alias());
        }
        if (details.englishName() != null) {
            department.setEnglishName(details.englishName());
        }
        if (details.description() != null) {
            department.setDescription(details.description());
        }
        if (details.capacity() != null) {
            department.setCapacity(details.capacity());
        }
        if (details.managerUserId() != null) {
            department.setManagerUserId(resolveManagerUserId(details.managerUserId()));
        }
        if (details.phone() != null) {
            department.setPhone(details.phone().isBlank() ? null : details.phone().trim());
        }
    }

    private Long resolveManagerUserId(Long managerUserId) {
        if (managerUserId == null || managerUserId <= 0) {
            return null;
        }
        departmentValidator.requireUser(managerUserId);
        return managerUserId;
    }

    private void addGroupLeader(SysDepartment department) {
        Long leader = department.getManagerUserId();
        if ("group".equals(department.getKind())
                && leader != null
                && leader > 0
                && department.getStatus() == UserStatus.ACTIVE.getValue()) {
            departmentOperations.addUsersToDepartment(department.getId(), List.of(leader));
        }
    }

    private Map<Long, UserBase> loadManagers(List<SysDepartment> departments) {
        List<Long> managerIds = departments.stream()
                .map(SysDepartment::getManagerUserId)
                .filter(id -> id != null && id > 0)
                .distinct()
                .toList();
        if (managerIds.isEmpty()) {
            // 不可返回 Map.of()：对 null key 的 get 会 NPE（部门未设主管时 managerUserId 为 null）
            return Collections.emptyMap();
        }
        return userBaseService.listByIds(managerIds).stream()
                .collect(Collectors.toMap(UserBase::getId, Function.identity(), (a, b) -> a));
    }

    /**
     * 批量查询主管主职位名称。
     *
     * @param managerIds 主管用户 ID
     * @return 用户 ID → 主职位名称
     */
    private Map<Long, String> loadManagerJobTitles(List<Long> managerIds) {
        if (managerIds == null || managerIds.isEmpty()) {
            return Collections.emptyMap();
        }
        List<Long> ids = managerIds.stream().filter(Objects::nonNull).distinct().toList();
        if (ids.isEmpty()) {
            return Collections.emptyMap();
        }
        return userPositionOperations.loadPrimaryPositionNamesByUserIds(ids);
    }

    private Map<Long, Integer> loadPositionCounts() {
        Map<Long, Integer> result = new HashMap<>();
        for (SysPositionMapper.DepartmentPositionCountRow row : sysPositionMapper.countByDepartment()) {
            if (row.departmentId() != null) {
                result.put(row.departmentId(), (int) row.positionCount());
            }
        }
        return result;
    }

    private DepartmentResponse toResponse(SysDepartment department) {
        UserBase manager = department.getManagerUserId() == null
                ? null
                : userBaseService.findById(department.getManagerUserId());
        String jobTitle = null;
        if (manager != null) {
            jobTitle = loadManagerJobTitles(List.of(manager.getId())).get(manager.getId());
        }
        int positionCount = (int) sysPositionMapper.countByDepartmentId(department.getId());
        return toResponse(department, manager, jobTitle, positionCount);
    }

    private DepartmentResponse toResponse(
            SysDepartment department, UserBase manager, String managerJobTitle, int positionCount) {
        OrgRefResponse managerRef = null;
        if (manager != null) {
            String displayName = manager.getNickname() != null && !manager.getNickname().isBlank()
                    ? manager.getNickname()
                    : manager.getUserCode();
            managerRef = new OrgRefResponse(manager.getId(), manager.getUserCode(), displayName);
        }
        return new DepartmentResponse(
                department.getId(),
                department.getParentId(),
                department.getDeptCode(),
                department.getDeptName(),
                department.getSortOrder(),
                department.getStatus(),
                department.getCreateTime(),
                department.getUpdateTime(),
                departmentOperations.findUserIdsByDepartment(department.getId()).size(),
                positionCount,
                department.getKind(),
                department.getCategory(),
                department.getAlias(),
                department.getEnglishName(),
                department.getDescription(),
                department.getCapacity(),
                department.getManagerUserId(),
                managerRef,
                managerJobTitle,
                department.getPhone());
    }
}
