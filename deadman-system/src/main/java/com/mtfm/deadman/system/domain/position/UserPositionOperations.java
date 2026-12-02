package com.mtfm.deadman.system.domain.position;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.mtfm.deadman.common.exception.BusinessException;
import com.mtfm.deadman.common.result.ResultCode;
import com.mtfm.deadman.system.domain.department.DepartmentOperations;
import com.mtfm.deadman.system.domain.department.DepartmentValidator;
import com.mtfm.deadman.system.models.request.org.PositionAssignmentItem;
import com.mtfm.deadman.system.models.request.org.ReplacePositionUsersRequest;
import com.mtfm.deadman.system.models.request.org.UserPositionBindingRequest;
import com.mtfm.deadman.system.entity.SysPosition;
import com.mtfm.deadman.system.entity.SysUserPosition;
import com.mtfm.deadman.system.entity.UserBase;
import com.mtfm.deadman.system.enums.PositionDutyType;
import com.mtfm.deadman.system.mapper.SysUserPositionMapper;
import com.mtfm.deadman.system.service.AdminChangeLog;
import com.mtfm.deadman.system.service.SysPositionService;
import com.mtfm.deadman.system.service.UserBaseService;
import com.mtfm.deadman.system.models.response.org.OrgRefResponse;
import com.mtfm.deadman.system.models.response.org.PositionAssignmentResponse;
import com.mtfm.deadman.system.models.response.org.UserPositionBindingResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.CollectionUtils;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 用户职位领域操作：维护用户在已绑定部门下的职位。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class UserPositionOperations {

    /** 0 表示无部门的全局职位关联，兼容原表 department_id 非空约束。 */
    private static final long GLOBAL_DEPARTMENT_ID = 0L;

    private final SysUserPositionMapper sysUserPositionMapper;
    private final SysPositionService sysPositionService;
    private final DepartmentOperations departmentOperations;
    private final DepartmentValidator departmentValidator;
    private final UserBaseService userBaseService;
    private final AdminChangeLog adminChangeLog;

    /**
     * 覆盖式绑定用户在各部门下的职位。
     *
     * @param userId   用户 ID
     * @param bindings 职位绑定列表，空列表表示清空
     */
    @Transactional(rollbackFor = Exception.class)
    public void replaceUserPositionBindings(Long userId, List<UserPositionBindingRequest> bindings) {
        departmentValidator.requireUser(userId);
        List<UserPositionBindingRequest> normalized = normalizeBindings(bindings);
        Set<Long> existingIds = new HashSet<>(sysUserPositionMapper.selectPositionIdsByUserId(userId));
        for (Long positionId : normalized.stream().map(UserPositionBindingRequest::positionId).distinct().sorted().toList()) {
            SysPosition position = lockPosition(positionId);
            if (!existingIds.contains(positionId)) checkCapacity(position, countUsers(positionId) + 1);
        }
        validateBindingsForUser(userId, normalized);

        sysUserPositionMapper.delete(new LambdaQueryWrapper<SysUserPosition>().eq(SysUserPosition::getUserId, userId));
        for (UserPositionBindingRequest binding : normalized) {
            sysUserPositionMapper.insert(SysUserPosition.builder()
                    .userId(userId)
                    .departmentId(binding.departmentId() == null ? GLOBAL_DEPARTMENT_ID : binding.departmentId())
                    .positionId(binding.positionId())
                    .dutyType(PositionDutyType.PRIMARY.code())
                    .build());
        }
    }

    /**
     * 查询用户在各部门下的职位绑定。
     *
     * @param userId 用户 ID
     * @return 职位绑定展示列表
     */
    public List<UserPositionBindingResponse> loadPositionBindingsByUserId(Long userId) {
        if (userId == null) {
            return List.of();
        }
        List<SysUserPosition> bindings = sysUserPositionMapper.selectList(new LambdaQueryWrapper<SysUserPosition>()
                .eq(SysUserPosition::getUserId, userId)
                .orderByAsc(SysUserPosition::getCreateTime));
        return toBindingVOs(bindings);
    }

    /**
     * 批量加载用户职位绑定。
     *
     * @param userIds 用户 ID 列表
     * @return 用户 ID 到职位绑定列表的映射
     */
    public Map<Long, List<UserPositionBindingResponse>> loadPositionBindingsByUserIds(List<Long> userIds) {
        if (CollectionUtils.isEmpty(userIds)) {
            return Collections.emptyMap();
        }
        List<SysUserPosition> bindings = sysUserPositionMapper.selectList(new LambdaQueryWrapper<SysUserPosition>()
                .in(SysUserPosition::getUserId, userIds)
                .orderByAsc(SysUserPosition::getCreateTime));
        Map<Long, List<UserPositionBindingResponse>> result = new HashMap<>();
        Map<Long, List<SysUserPosition>> grouped = bindings.stream()
                .collect(Collectors.groupingBy(SysUserPosition::getUserId));
        for (Map.Entry<Long, List<SysUserPosition>> entry : grouped.entrySet()) {
            result.put(entry.getKey(), toBindingVOs(entry.getValue()));
        }
        return result;
    }

    /**
     * 删除用户全部职位绑定。
     *
     * @param userId 用户 ID
     */
    @Transactional(rollbackFor = Exception.class)
    public void removeByUserId(Long userId) {
        sysUserPositionMapper.delete(new LambdaQueryWrapper<SysUserPosition>().eq(SysUserPosition::getUserId, userId));
    }

    /**
     * 判断职位是否仍有关联用户。
     *
     * @param positionId 职位 ID
     * @return 是否存在关联用户
     */
    public boolean hasUsersInPosition(Long positionId) {
        return countUsers(positionId) > 0;
    }

    public long countUsers(Long positionId) {
        return sysUserPositionMapper.countUsersByPositionId(positionId);
    }

    /**
     * 查询职位已分配用户 ID（兼容旧调用）。
     *
     * @param positionId 职位 ID
     * @return 用户 ID 列表
     */
    public List<Long> listUsers(Long positionId) {
        return listAssignments(positionId).stream().map(PositionAssignmentResponse::userId).toList();
    }

    /**
     * 批量加载用户主职位名称（优先 duty_type=PRIMARY，其次最早绑定）。
     *
     * @param userIds 用户 ID 列表
     * @return 用户 ID 到主职位名称的映射
     */
    public Map<Long, String> loadPrimaryPositionNamesByUserIds(List<Long> userIds) {
        if (CollectionUtils.isEmpty(userIds)) {
            return Collections.emptyMap();
        }
        List<SysUserPosition> bindings = sysUserPositionMapper.selectList(new LambdaQueryWrapper<SysUserPosition>()
                .in(SysUserPosition::getUserId, userIds)
                .orderByAsc(SysUserPosition::getDutyType)
                .orderByAsc(SysUserPosition::getCreateTime)
                .orderByAsc(SysUserPosition::getId));
        if (bindings.isEmpty()) {
            return Collections.emptyMap();
        }
        Map<Long, Long> primaryPositionIds = new LinkedHashMap<>();
        for (SysUserPosition binding : bindings) {
            primaryPositionIds.putIfAbsent(binding.getUserId(), binding.getPositionId());
        }
        Map<Long, OrgRefResponse> positionRefs = loadPositionRefs(List.copyOf(new HashSet<>(primaryPositionIds.values())));
        Map<Long, String> result = new HashMap<>();
        for (Map.Entry<Long, Long> entry : primaryPositionIds.entrySet()) {
            OrgRefResponse ref = positionRefs.get(entry.getValue());
            if (ref != null) {
                result.put(entry.getKey(), ref.name());
            }
        }
        return result;
    }

    /**
     * 查询职位在职人员分配明细。
     *
     * @param positionId 职位 ID
     * @return 分配明细列表
     */
    public List<PositionAssignmentResponse> listAssignments(Long positionId) {
        sysPositionService.requireById(positionId);
        List<SysUserPosition> links = sysUserPositionMapper.selectList(new LambdaQueryWrapper<SysUserPosition>()
                .eq(SysUserPosition::getPositionId, positionId)
                .orderByAsc(SysUserPosition::getCreateTime)
                .orderByAsc(SysUserPosition::getId));
        if (links.isEmpty()) {
            return List.of();
        }
        // 同一用户可能因历史数据出现多行，按 userId 去重保留最早分配。
        Map<Long, SysUserPosition> uniqueByUser = new LinkedHashMap<>();
        for (SysUserPosition link : links) {
            uniqueByUser.putIfAbsent(link.getUserId(), link);
        }
        List<Long> userIds = List.copyOf(uniqueByUser.keySet());
        Map<Long, UserBase> users = userBaseService.listByIds(userIds).stream()
                .collect(Collectors.toMap(UserBase::getId, user -> user, (a, b) -> a));
        Map<Long, OrgRefResponse> primaryDepts = departmentOperations.loadPrimaryDepartmentRefsByUserIds(userIds);
        List<PositionAssignmentResponse> result = new ArrayList<>(uniqueByUser.size());
        for (SysUserPosition link : uniqueByUser.values()) {
            UserBase user = users.get(link.getUserId());
            if (user == null) {
                continue;
            }
            OrgRefResponse primary = primaryDepts.get(user.getId());
            result.add(new PositionAssignmentResponse(
                    user.getId(),
                    user.getUserCode(),
                    user.getNickname(),
                    user.getAvatarFileId(),
                    primary == null ? null : primary.name(),
                    PositionDutyType.fromCode(link.getDutyType()),
                    link.getEffectiveAt(),
                    link.getCreateTime()));
        }
        return result;
    }

    /**
     * 覆盖式替换职位在职人员。
     *
     * @param positionId 职位 ID
     * @param request   替换请求
     */
    @Transactional(rollbackFor = Exception.class)
    public void replacePositionUsers(Long positionId, ReplacePositionUsersRequest request) {
        List<PositionAssignmentItem> assignments = resolveAssignments(request);
        SysPosition position = lockPosition(positionId);
        Map<Long, PositionAssignmentItem> targetMap = new LinkedHashMap<>();
        for (PositionAssignmentItem item : assignments) {
            if (item == null || item.userId() == null) {
                continue;
            }
            targetMap.putIfAbsent(item.userId(), item);
        }
        Set<Long> target = targetMap.keySet();
        Map<Long, SysUserPosition> currentLinks = sysUserPositionMapper.selectList(new LambdaQueryWrapper<SysUserPosition>()
                        .eq(SysUserPosition::getPositionId, positionId))
                .stream()
                .collect(Collectors.toMap(SysUserPosition::getUserId, link -> link, (a, b) -> a, LinkedHashMap::new));
        Set<Long> current = currentLinks.keySet();
        Set<Long> added = new HashSet<>(target);
        added.removeAll(current);
        Set<Long> removed = new HashSet<>(current);
        removed.removeAll(target);
        Set<Long> retained = new HashSet<>(target);
        retained.retainAll(current);

        if (!added.isEmpty()) {
            departmentValidator.requirePositionForDepartment(position.getDepartmentId(), positionId);
            departmentValidator.requireUsersExist(List.copyOf(added));
        }
        checkCapacity(position, target.size());

        Long departmentId = position.getDepartmentId();
        Long bindDepartmentId = departmentId == null ? GLOBAL_DEPARTMENT_ID : departmentId;
        for (Long userId : added) {
            if (departmentId != null && !departmentOperations.findDepartmentIdsByUser(userId).contains(departmentId)) {
                throw new BusinessException(ResultCode.BAD_REQUEST, "用户未绑定岗位所属部门");
            }
            PositionAssignmentItem item = targetMap.get(userId);
            PositionDutyType dutyType = PositionDutyType.fromNullable(item.dutyType());
            sysUserPositionMapper.insert(SysUserPosition.builder()
                    .userId(userId)
                    .positionId(positionId)
                    .departmentId(bindDepartmentId)
                    .dutyType(dutyType.code())
                    .effectiveAt(item.effectiveAt())
                    .build());
        }
        for (Long userId : retained) {
            PositionAssignmentItem item = targetMap.get(userId);
            PositionDutyType dutyType = PositionDutyType.fromNullable(item.dutyType());
            sysUserPositionMapper.update(null, new LambdaUpdateWrapper<SysUserPosition>()
                    .eq(SysUserPosition::getPositionId, positionId)
                    .eq(SysUserPosition::getUserId, userId)
                    .set(SysUserPosition::getDutyType, dutyType.code())
                    .set(SysUserPosition::getEffectiveAt, item.effectiveAt()));
        }
        if (!removed.isEmpty()) {
            sysUserPositionMapper.delete(new LambdaQueryWrapper<SysUserPosition>()
                    .eq(SysUserPosition::getPositionId, positionId)
                    .in(SysUserPosition::getUserId, removed));
        }

        boolean notify = request != null && Boolean.TRUE.equals(request.notifyUsers());
        boolean writeAudit = request != null && Boolean.TRUE.equals(request.writeAudit());
        if (notify) {
            log.info("职位分配通知: positionId={}, added={}, removed={}, retained={}",
                    positionId, added, removed, retained);
        }
        if (writeAudit) {
            adminChangeLog.record(
                    "position",
                    position.getPositionName(),
                    position.getPositionCode(),
                    "assign-users",
                    List.of(
                            new AdminChangeLog.Change("added", String.valueOf(added.size())),
                            new AdminChangeLog.Change("removed", String.valueOf(removed.size())),
                            new AdminChangeLog.Change("retained", String.valueOf(retained.size()))));
            log.info("职位分配审计: positionId={}, added={}, removed={}, retained={}",
                    positionId, added, removed, retained);
        } else {
            log.info("职位分配完成: positionId={}, targetSize={}, added={}, removed={}",
                    positionId, target.size(), added.size(), removed.size());
        }
    }

    /**
     * 兼容旧签名：按用户 ID 列表覆盖，任职类型固定主职、即刻生效。
     *
     * @param positionId 职位 ID
     * @param userIds    用户 ID 列表
     */
    @Transactional(rollbackFor = Exception.class)
    public void replacePositionUsers(Long positionId, List<Long> userIds) {
        replacePositionUsers(positionId, new ReplacePositionUsersRequest(null, userIds, null, null));
    }

    private List<PositionAssignmentItem> resolveAssignments(ReplacePositionUsersRequest request) {
        if (request == null) {
            return List.of();
        }
        if (!CollectionUtils.isEmpty(request.assignments())) {
            return request.assignments().stream()
                    .filter(Objects::nonNull)
                    .filter(item -> item.userId() != null)
                    .toList();
        }
        if (CollectionUtils.isEmpty(request.userIds())) {
            return List.of();
        }
        return request.userIds().stream()
                .filter(Objects::nonNull)
                .map(userId -> new PositionAssignmentItem(userId, PositionDutyType.PRIMARY, null))
                .toList();
    }

    private SysPosition lockPosition(Long positionId) {
        return sysPositionService.lockById(positionId);
    }

    private void checkCapacity(SysPosition position, long total) {
        if (position.getCapacity() != null && position.getCapacity() > 0 && total > position.getCapacity()) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "待添加人数超过编制上限");
        }
    }

    private void validateBindingsForUser(Long userId, List<UserPositionBindingRequest> bindings) {
        if (bindings.isEmpty()) {
            return;
        }
        Set<Long> userDeptIds = new HashSet<>(departmentOperations.findDepartmentIdsByUser(userId));
        Set<String> uniquePairs = new HashSet<>();
        for (UserPositionBindingRequest binding : bindings) {
            if (binding.departmentId() != null && !userDeptIds.contains(binding.departmentId())) {
                throw new BusinessException(ResultCode.BAD_REQUEST, "用户未绑定部门: " + binding.departmentId());
            }
            String pairKey = binding.departmentId() + ":" + binding.positionId();
            if (!uniquePairs.add(pairKey)) {
                throw new BusinessException(ResultCode.BAD_REQUEST, "职位绑定重复");
            }
            var position = departmentValidator.requirePositionForDepartment(binding.departmentId(), binding.positionId());
            // 没有部门时只接受全局职位，不能绕过部门归属约束。
            if (binding.departmentId() == null && position.getDepartmentId() != null) {
                throw new BusinessException(ResultCode.BAD_REQUEST, "未绑定部门时只能选择全局职位");
            }
        }
    }

    private List<UserPositionBindingRequest> normalizeBindings(List<UserPositionBindingRequest> bindings) {
        if (bindings == null || bindings.isEmpty()) {
            return List.of();
        }
        List<UserPositionBindingRequest> result = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        for (UserPositionBindingRequest binding : bindings) {
            if (binding == null || binding.positionId() == null) {
                continue;
            }
            String key = binding.departmentId() + ":" + binding.positionId();
            if (seen.add(key)) {
                result.add(binding);
            }
        }
        return result;
    }

    private List<UserPositionBindingResponse> toBindingVOs(List<SysUserPosition> bindings) {
        if (bindings == null || bindings.isEmpty()) {
            return List.of();
        }
        List<Long> deptIds = bindings.stream().map(SysUserPosition::getDepartmentId).filter(Objects::nonNull).distinct()
                .toList();
        List<Long> positionIds = bindings.stream().map(SysUserPosition::getPositionId).distinct().toList();
        Map<Long, OrgRefResponse> deptRefs = departmentOperations.loadDepartmentRefs(deptIds);
        Map<Long, OrgRefResponse> positionRefs = loadPositionRefs(positionIds);
        return bindings.stream()
                .map(binding -> new UserPositionBindingResponse(
                        deptRefs.get(binding.getDepartmentId()), positionRefs.get(binding.getPositionId())))
                .filter(bindingResponse -> bindingResponse.position() != null)
                .toList();
    }

    private Map<Long, OrgRefResponse> loadPositionRefs(List<Long> positionIds) {
        if (positionIds == null || positionIds.isEmpty()) {
            return Collections.emptyMap();
        }
        List<Long> ids = positionIds.stream().filter(Objects::nonNull).distinct().toList();
        if (ids.isEmpty()) {
            return Collections.emptyMap();
        }
        return sysPositionService.listByIds(ids).stream()
                .collect(Collectors.toMap(
                        SysPosition::getId,
                        position -> new OrgRefResponse(
                                position.getId(), position.getPositionCode(), position.getPositionName())));
    }
}
