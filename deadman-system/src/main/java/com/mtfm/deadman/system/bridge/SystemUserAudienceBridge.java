package com.mtfm.deadman.system.bridge;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.mtfm.deadman.common.enums.UserStatus;
import com.mtfm.deadman.common.spi.UserAudienceBridge;
import com.mtfm.deadman.system.entity.SysDepartment;
import com.mtfm.deadman.system.entity.SysPosition;
import com.mtfm.deadman.system.entity.SysUserDepartment;
import com.mtfm.deadman.system.entity.SysUserPosition;
import com.mtfm.deadman.system.entity.UserBase;
import com.mtfm.deadman.system.mapper.SysUserDepartmentMapper;
import com.mtfm.deadman.system.mapper.SysUserPositionMapper;
import com.mtfm.deadman.system.service.SysDepartmentService;
import com.mtfm.deadman.system.service.SysPositionService;
import com.mtfm.deadman.system.service.UserBaseService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.util.CollectionUtils;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 用户受众解析的 system 侧实现：按用户/部门/职位返回启用中的用户 ID。
 */
@Component
@RequiredArgsConstructor
public class SystemUserAudienceBridge implements UserAudienceBridge {

    private final UserBaseService userBaseService;
    private final SysDepartmentService sysDepartmentService;
    private final SysPositionService sysPositionService;
    private final SysUserDepartmentMapper sysUserDepartmentMapper;
    private final SysUserPositionMapper sysUserPositionMapper;

    /**
     * {@inheritDoc}
     */
    @Override
    public List<Long> findActiveUserIds(Collection<Long> userIds) {
        if (CollectionUtils.isEmpty(userIds)) {
            return List.of();
        }
        List<Long> distinctIds = distinctNonNull(userIds);
        if (distinctIds.isEmpty()) {
            return List.of();
        }
        Set<Long> active = userBaseService.listByIds(distinctIds).stream()
                .filter(this::isActive)
                .map(UserBase::getId)
                .collect(Collectors.toCollection(LinkedHashSet::new));
        List<Long> result = new ArrayList<>();
        for (Long id : distinctIds) {
            if (active.contains(id)) {
                result.add(id);
            }
        }
        return result;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public boolean allDepartmentsExist(Collection<Long> departmentIds) {
        if (CollectionUtils.isEmpty(departmentIds)) {
            return true;
        }
        List<Long> distinctIds = distinctNonNull(departmentIds);
        if (distinctIds.isEmpty()) {
            return true;
        }
        List<SysDepartment> found = sysDepartmentService.listByIds(distinctIds);
        return found.size() == distinctIds.size();
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public boolean allPositionsExist(Collection<Long> positionIds) {
        if (CollectionUtils.isEmpty(positionIds)) {
            return true;
        }
        List<Long> distinctIds = distinctNonNull(positionIds);
        if (distinctIds.isEmpty()) {
            return true;
        }
        List<SysPosition> found = sysPositionService.listByIds(distinctIds);
        return found.size() == distinctIds.size();
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public List<Long> findActiveUserIdsByDepartmentIds(Collection<Long> departmentIds) {
        if (CollectionUtils.isEmpty(departmentIds)) {
            return List.of();
        }
        List<Long> distinctDeptIds = distinctNonNull(departmentIds);
        if (distinctDeptIds.isEmpty()) {
            return List.of();
        }
        List<SysUserDepartment> bindings = sysUserDepartmentMapper.selectList(new LambdaQueryWrapper<SysUserDepartment>()
                .in(SysUserDepartment::getDeptId, distinctDeptIds));
        return filterActiveFromBindings(bindings.stream().map(SysUserDepartment::getUserId).toList());
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public List<Long> findActiveUserIdsByPositionIds(Collection<Long> positionIds) {
        if (CollectionUtils.isEmpty(positionIds)) {
            return List.of();
        }
        List<Long> distinctPositionIds = distinctNonNull(positionIds);
        if (distinctPositionIds.isEmpty()) {
            return List.of();
        }
        List<SysUserPosition> bindings = sysUserPositionMapper.selectList(new LambdaQueryWrapper<SysUserPosition>()
                .in(SysUserPosition::getPositionId, distinctPositionIds));
        return filterActiveFromBindings(bindings.stream().map(SysUserPosition::getUserId).toList());
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public List<Long> findAllActiveUserIds() {
        return userBaseService.listActive().stream()
                .map(UserBase::getId)
                .toList();
    }

    private List<Long> filterActiveFromBindings(List<Long> rawUserIds) {
        if (rawUserIds.isEmpty()) {
            return List.of();
        }
        List<Long> distinctIds = distinctNonNull(rawUserIds);
        Set<Long> active = userBaseService.listByIds(distinctIds).stream()
                .filter(this::isActive)
                .map(UserBase::getId)
                .collect(Collectors.toCollection(LinkedHashSet::new));
        return distinctIds.stream().filter(active::contains).toList();
    }

    private boolean isActive(UserBase user) {
        return user.getStatus() != null && user.getStatus() == UserStatus.ACTIVE.getValue();
    }

    private static List<Long> distinctNonNull(Collection<Long> ids) {
        return new ArrayList<>(new LinkedHashSet<>(ids.stream().filter(Objects::nonNull).toList()));
    }
}
