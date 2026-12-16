package com.mtfm.deadman.system.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.mtfm.deadman.common.enums.UserStatus;
import com.mtfm.deadman.system.entity.SysDepartment;
import com.mtfm.deadman.system.entity.SysRole;
import com.mtfm.deadman.system.entity.UserBase;
import com.mtfm.deadman.system.mapper.SysDepartmentMapper;
import com.mtfm.deadman.system.mapper.SysRoleMapper;
import com.mtfm.deadman.system.mapper.UserBaseMapper;
import com.mtfm.deadman.system.models.response.overview.OverviewStatsResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/**
 * 系统概览聚合统计。
 */
@Service
@RequiredArgsConstructor
public class OverviewStatsService {

    private final UserBaseMapper userBaseMapper;
    private final SysDepartmentMapper sysDepartmentMapper;
    private final SysRoleMapper sysRoleMapper;

    /**
     * 统计用户 / 部门 / 角色规模，避免前端全量拉列表再计数。
     *
     * @return 概览统计
     */
    public OverviewStatsResponse stats() {
        long userTotal = nullToZero(userBaseMapper.selectCount(new LambdaQueryWrapper<>()));
        long userActive = nullToZero(userBaseMapper.selectCount(new LambdaQueryWrapper<UserBase>()
                .eq(UserBase::getStatus, UserStatus.ACTIVE.getValue())));
        long userDisabled = nullToZero(userBaseMapper.selectCount(new LambdaQueryWrapper<UserBase>()
                .eq(UserBase::getStatus, UserStatus.DISABLED.getValue())));
        long deptTotal = nullToZero(sysDepartmentMapper.selectCount(new LambdaQueryWrapper<SysDepartment>()));
        long roleTotal = nullToZero(sysRoleMapper.selectCount(new LambdaQueryWrapper<SysRole>()));
        long roleBuiltin = nullToZero(sysRoleMapper.selectCount(new LambdaQueryWrapper<SysRole>()
                .eq(SysRole::getSystemBuiltin, 1)));
        long roleCustom = Math.max(0L, roleTotal - roleBuiltin);
        return new OverviewStatsResponse(
                userTotal,
                userActive,
                userDisabled,
                deptTotal,
                roleTotal,
                roleBuiltin,
                roleCustom);
    }

    private static long nullToZero(Long value) {
        return value == null ? 0L : value;
    }
}
