package com.mtfm.deadman.system.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.mtfm.deadman.system.entity.SysPosition;
import com.mtfm.deadman.system.mapper.SysPositionMapper;
import com.mtfm.deadman.system.models.params.org.PositionPageQuery;
import com.mtfm.deadman.system.support.SystemErrorCodes;
import com.mtfm.deadman.system.support.SystemMessages;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.util.List;

/**
 * 职位基础数据。只提供职位场景需要的读写，不暴露通用 CRUD。
 */
@Service
@RequiredArgsConstructor
public class SysPositionService {

    private final SysPositionMapper sysPositionMapper;

    /**
     * 按 ID 读取职位，不存在时返回 null。
     *
     * @param positionId 职位 ID
     * @return 职位，不存在时为 null
     */
    public SysPosition findById(Long positionId) {
        return sysPositionMapper.selectById(positionId);
    }

    /**
     * 根据 ID 获取职位，不存在时抛业务异常。
     *
     * @param positionId 职位 ID
     * @return 职位实体
     */
    public SysPosition requireById(Long positionId) {
        SysPosition position = findById(positionId);
        if (position == null) {
            throw SystemMessages.of(SystemErrorCodes.POSITION_NOT_FOUND);
        }
        return position;
    }

    /**
     * 按 ID 批量读取。空列表返回空结果。
     *
     * @param positionIds 职位 ID 列表
     * @return 职位列表
     */
    public List<SysPosition> listByIds(List<Long> positionIds) {
        if (positionIds == null || positionIds.isEmpty()) {
            return List.of();
        }
        return sysPositionMapper.selectByIds(positionIds);
    }

    /**
     * 按排序号、职位编码列出职位。传入部门时包含该部门职位和全局职位。
     *
     * @param departmentId 部门 ID，null 表示全部
     * @return 职位列表
     */
    public List<SysPosition> listOrdered(Long departmentId) {
        LambdaQueryWrapper<SysPosition> wrapper = new LambdaQueryWrapper<SysPosition>()
                .orderByAsc(SysPosition::getSortOrder)
                .orderByAsc(SysPosition::getPositionCode);
        if (departmentId != null) {
            wrapper.and(w -> w.eq(SysPosition::getDepartmentId, departmentId)
                    .or()
                    .isNull(SysPosition::getDepartmentId));
        }
        return sysPositionMapper.selectList(wrapper);
    }

    /**
     * 分页查询职位。
     *
     * @param query 分页与筛选
     * @return 职位分页
     */
    public Page<SysPosition> page(PositionPageQuery query) {
        PositionPageQuery safe = query == null ? new PositionPageQuery() : query;
        LambdaQueryWrapper<SysPosition> wrapper = new LambdaQueryWrapper<SysPosition>()
                .orderByAsc(SysPosition::getSortOrder)
                .orderByAsc(SysPosition::getPositionCode);
        if (StringUtils.hasText(safe.getKeyword())) {
            String keyword = safe.getKeyword().trim();
            wrapper.and(w -> w.like(SysPosition::getPositionCode, keyword)
                    .or()
                    .like(SysPosition::getPositionName, keyword));
        }
        if (safe.getStatus() != null) {
            wrapper.eq(SysPosition::getStatus, safe.getStatus());
        }
        applyScopeFilter(wrapper, safe);
        return sysPositionMapper.selectPage(
                new Page<>(safe.resolvedCurrent(), safe.resolvedSize()), wrapper);
    }

    private void applyScopeFilter(LambdaQueryWrapper<SysPosition> wrapper, PositionPageQuery query) {
        String scope = StringUtils.hasText(query.getScope()) ? query.getScope().trim().toLowerCase() : "all";
        if ("global".equals(scope) || Boolean.TRUE.equals(query.getGlobalOnly())) {
            wrapper.isNull(SysPosition::getDepartmentId);
            return;
        }
        if ("department".equals(scope)) {
            wrapper.isNotNull(SysPosition::getDepartmentId);
            if (query.getDepartmentId() != null) {
                wrapper.eq(SysPosition::getDepartmentId, query.getDepartmentId());
            }
            return;
        }
        if (query.getDepartmentId() != null) {
            wrapper.eq(SysPosition::getDepartmentId, query.getDepartmentId());
        }
    }

    /**
     * 按 ID 加行锁读取，不存在时再按主键确认。
     *
     * @param positionId 职位 ID
     * @return 已锁定的职位
     */
    public SysPosition lockById(Long positionId) {
        SysPosition position = sysPositionMapper.selectOne(new LambdaQueryWrapper<SysPosition>()
                .eq(SysPosition::getId, positionId)
                .last("FOR UPDATE"));
        if (position == null) {
            return requireById(positionId);
        }
        return position;
    }

    /**
     * 职位编码是否已存在。
     *
     * @param positionCode 职位编码
     * @return 是否已存在
     */
    public boolean existsByCode(String positionCode) {
        Long count = sysPositionMapper.selectCount(new LambdaQueryWrapper<SysPosition>()
                .eq(SysPosition::getPositionCode, positionCode));
        return count != null && count > 0;
    }

    /**
     * 插入职位。
     *
     * @param position 职位
     */
    public void insert(SysPosition position) {
        sysPositionMapper.insert(position);
    }

    /**
     * 按主键更新职位。
     *
     * @param position 职位
     */
    public void update(SysPosition position) {
        sysPositionMapper.updateById(position);
    }

    /**
     * 批量更新职位启停状态。
     *
     * @param positionIds 职位 ID 列表
     * @param status      目标状态
     */
    public void updateStatus(List<Long> positionIds, Integer status) {
        sysPositionMapper.update(null, new LambdaUpdateWrapper<SysPosition>()
                .in(SysPosition::getId, positionIds)
                .set(SysPosition::getStatus, status));
    }

    /**
     * 逻辑删除职位。
     *
     * @param positionId 职位 ID
     */
    public void deleteById(Long positionId) {
        sysPositionMapper.deleteById(positionId);
    }
}
