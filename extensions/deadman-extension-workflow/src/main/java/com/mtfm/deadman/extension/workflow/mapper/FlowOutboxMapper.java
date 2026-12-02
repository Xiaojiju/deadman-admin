package com.mtfm.deadman.extension.workflow.mapper;

import java.time.LocalDateTime;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Update;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.mtfm.deadman.extension.workflow.entity.FlowOutbox;

/**
 * 服务节点出站 Mapper。
 */
@Mapper
public interface FlowOutboxMapper extends BaseMapper<FlowOutbox> {

    /**
     * CAS 认领：仅 QUEUED → RUNNING，attempt_count 自增。
     *
     * @param id 出站 ID
     * @return 影响行数；0 表示已被认领
     */
    @Update("""
            UPDATE flow_outbox
            SET status = 'RUNNING',
                attempt_count = COALESCE(attempt_count, 0) + 1,
                update_time = CURRENT_TIMESTAMP
            WHERE id = #{id}
              AND status = 'QUEUED'
              AND is_deleted = 0
            """)
    int claimQueued(@Param("id") Long id);

    /**
     * CAS 成功：仅 RUNNING → SUCCEEDED。
     *
     * @param id           出站 ID
     * @param responseBody 响应体
     * @return 影响行数
     */
    @Update("""
            UPDATE flow_outbox
            SET status = 'SUCCEEDED',
                response_body = #{responseBody},
                last_error = NULL,
                update_time = CURRENT_TIMESTAMP
            WHERE id = #{id}
              AND status = 'RUNNING'
              AND is_deleted = 0
            """)
    int markSucceededIfRunning(@Param("id") Long id, @Param("responseBody") String responseBody);

    /**
     * 回收超时 RUNNING → QUEUED，供崩溃恢复。
     *
     * @param deadline update_time 早于此刻视为超时
     * @return 回收条数
     */
    @Update("""
            UPDATE flow_outbox
            SET status = 'QUEUED',
                next_retry_at = CURRENT_TIMESTAMP,
                update_time = CURRENT_TIMESTAMP
            WHERE status = 'RUNNING'
              AND update_time < #{deadline}
              AND is_deleted = 0
            """)
    int reclaimStaleRunning(@Param("deadline") LocalDateTime deadline);

    /**
     * CAS 跳过：仅 FAILED → SKIPPED（QUEUED 须先失败或等调度）。
     *
     * @param id           出站 ID
     * @param lastError    审计错误字段
     * @param responseBody 跳过响应体
     * @return 影响行数；0 表示状态已变
     */
    @Update("""
            UPDATE flow_outbox
            SET status = 'SKIPPED',
                last_error = #{lastError},
                response_body = #{responseBody},
                update_time = CURRENT_TIMESTAMP
            WHERE id = #{id}
              AND status = 'FAILED'
              AND is_deleted = 0
            """)
    int markSkippedIfFailed(
            @Param("id") Long id,
            @Param("lastError") String lastError,
            @Param("responseBody") String responseBody);

    /**
     * 实例驳回/退回：作废尚未成功的出站（QUEUED/FAILED → CANCELLED）。
     *
     * @param instanceId 实例
     * @param lastError  原因
     * @return 影响行数
     */
    @Update("""
            UPDATE flow_outbox
            SET status = 'CANCELLED',
                last_error = #{lastError},
                update_time = CURRENT_TIMESTAMP
            WHERE instance_id = #{instanceId}
              AND status IN ('QUEUED', 'FAILED')
              AND is_deleted = 0
            """)
    int cancelOpenByInstance(@Param("instanceId") Long instanceId, @Param("lastError") String lastError);

    /**
     * 在途 RUNNING 标记取消意图（仍可能打出一次 HTTP；唤醒前再校验令牌）。
     *
     * @param instanceId 实例
     * @param lastError  原因
     * @return 影响行数
     */
    @Update("""
            UPDATE flow_outbox
            SET status = 'CANCELLED',
                last_error = #{lastError},
                update_time = CURRENT_TIMESTAMP
            WHERE instance_id = #{instanceId}
              AND status = 'RUNNING'
              AND is_deleted = 0
            """)
    int cancelRunningByInstance(@Param("instanceId") Long instanceId, @Param("lastError") String lastError);

    /**
     * CAS 失败回写：仅 RUNNING → FAILED/QUEUED，避免盖掉 SUCCEEDED。
     *
     * @param id           出站
     * @param status       FAILED 或 QUEUED
     * @param lastError    错误
     * @param nextRetryAt  下次重试（QUEUED 时）
     * @param attemptCount 当前 attempt（fencing）
     * @return 影响行数
     */
    @Update("""
            UPDATE flow_outbox
            SET status = #{status},
                last_error = #{lastError},
                next_retry_at = COALESCE(#{nextRetryAt}, next_retry_at),
                update_time = CURRENT_TIMESTAMP
            WHERE id = #{id}
              AND status = 'RUNNING'
              AND attempt_count = #{attemptCount}
              AND is_deleted = 0
            """)
    int markFailedOrRetryIfRunning(
            @Param("id") Long id,
            @Param("status") String status,
            @Param("lastError") String lastError,
            @Param("nextRetryAt") LocalDateTime nextRetryAt,
            @Param("attemptCount") Integer attemptCount);
}
