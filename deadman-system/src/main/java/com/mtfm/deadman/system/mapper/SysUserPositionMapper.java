package com.mtfm.deadman.system.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.mtfm.deadman.system.entity.SysUserPosition;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/**
 * 用户职位关联 Mapper。
 */
@Mapper
public interface SysUserPositionMapper extends BaseMapper<SysUserPosition> {

    /**
     * 查询用户绑定的职位 ID 列表。
     */
    @Select("""
            SELECT up.position_id
            FROM sys_user_position up
            INNER JOIN sys_position p ON up.position_id = p.id AND p.is_deleted = 0
            WHERE up.user_id = #{userId}
            ORDER BY up.create_time ASC, up.position_id ASC
            """)
    List<Long> selectPositionIdsByUserId(@Param("userId") Long userId);

    /**
     * 统计绑定指定职位的用户数。
     */
    @Select("""
            SELECT COUNT(DISTINCT up.user_id)
            FROM sys_user_position up
            WHERE up.position_id = #{positionId}
            """)
    long countUsersByPositionId(@Param("positionId") Long positionId);

    /**
     * 批量统计多个职位的在岗人数，避免列表页逐行 count。
     *
     * @param positionIds 职位 ID 列表
     * @return 职位人数行
     */
    @Select("""
            <script>
            SELECT up.position_id AS positionId, COUNT(DISTINCT up.user_id) AS userCount
            FROM sys_user_position up
            WHERE up.position_id IN
            <foreach collection='positionIds' item='positionId' open='(' separator=',' close=')'>
              #{positionId}
            </foreach>
            GROUP BY up.position_id
            </script>
            """)
    List<PositionUserCountRow> countUsersByPositionIds(@Param("positionIds") List<Long> positionIds);

    /**
     * 职位在岗人数。
     *
     * @param positionId 职位 ID
     * @param userCount  去重用户数
     */
    record PositionUserCountRow(Long positionId, long userCount) {
    }
}
