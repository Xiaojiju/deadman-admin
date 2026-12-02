package com.mtfm.deadman.extension.workflow.entity;

import java.time.LocalDateTime;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 服务节点出站消息（异步 Webhook，与推进事务解耦）。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@TableName("flow_outbox")
public class FlowOutbox {

    /** 主键 */
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /** 所属实例 */
    private Long instanceId;

    /** 关联 WAIT 令牌键 */
    private String tokenKey;

    /** SERVICE 节点编码 */
    private String nodeCode;

    /** 回调 URL */
    private String url;

    /** HTTP 方法 */
    private String method;

    /** 请求体 JSON */
    private String requestBody;

    /** QUEUED/RUNNING/SUCCEEDED/FAILED */
    private String status;

    /** 已尝试次数 */
    private Integer attemptCount;

    /** 下次重试时间 */
    private LocalDateTime nextRetryAt;

    /** 最近错误 */
    private String lastError;

    /** 响应体（截断存储） */
    private String responseBody;

    /** 超时毫秒 */
    private Integer timeoutMs;

    /** 逻辑删除 */
    @TableLogic
    private Integer isDeleted;

    /** 创建时间 */
    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    /** 更新时间 */
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;
}
