package com.mtfm.deadman.extension.workflow.mapper;

import java.time.LocalDateTime;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Update;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.mtfm.deadman.extension.workflow.entity.FlowTask;

/**
 * 流程任务 Mapper。
 */
@Mapper
public interface FlowTaskMapper extends BaseMapper<FlowTask> {

    /**
     * CAS：仅 PENDING → 目标状态（转办等）。
     *
     * @param id          任务
     * @param status      目标状态
     * @param commentText 批注
     * @param completedAt 完成时间
     * @return 影响行数
     */
    @Update("""
            UPDATE flow_task
            SET status = #{status},
                comment_text = #{commentText},
                completed_at = #{completedAt},
                update_time = CURRENT_TIMESTAMP
            WHERE id = #{id}
              AND status = 'PENDING'
              AND is_deleted = 0
            """)
    int casPendingStatus(
            @Param("id") Long id,
            @Param("status") String status,
            @Param("commentText") String commentText,
            @Param("completedAt") LocalDateTime completedAt);
}
