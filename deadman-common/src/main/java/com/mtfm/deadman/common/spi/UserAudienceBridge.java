package com.mtfm.deadman.common.spi;

import java.util.Collection;
import java.util.List;

/**
 * 用户受众解析 SPI，由 system 模块实现；通知等模块按用户/部门/职位解析启用中的用户 ID。
 */
public interface UserAudienceBridge {

    /**
     * 过滤出仍存在且启用的用户 ID，保持首次出现顺序并去重。
     *
     * @param userIds 待过滤的用户 ID
     * @return 启用中的用户 ID
     */
    List<Long> findActiveUserIds(Collection<Long> userIds);

    /**
     * 判断部门是否全部存在（未删除）。
     *
     * @param departmentIds 部门 ID
     * @return 全部存在为 true；空集合视为 true
     */
    boolean allDepartmentsExist(Collection<Long> departmentIds);

    /**
     * 判断职位是否全部存在（未删除）。
     *
     * @param positionIds 职位 ID
     * @return 全部存在为 true；空集合视为 true
     */
    boolean allPositionsExist(Collection<Long> positionIds);

    /**
     * 查询部门下启用中的用户 ID（去重）。
     *
     * @param departmentIds 部门 ID
     * @return 启用用户 ID
     */
    List<Long> findActiveUserIdsByDepartmentIds(Collection<Long> departmentIds);

    /**
     * 查询职位下启用中的用户 ID（去重）。
     *
     * @param positionIds 职位 ID
     * @return 启用用户 ID
     */
    List<Long> findActiveUserIdsByPositionIds(Collection<Long> positionIds);

    /**
     * 列出全部启用中的用户 ID。
     *
     * @return 启用用户 ID
     */
    List<Long> findAllActiveUserIds();
}
