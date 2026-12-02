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
 * 流程执行令牌：引擎推进真源（替代用任务表反推并行进度）。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@TableName("flow_token")
public class FlowToken {

    /** 主键 */
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /** 所属实例 */
    private Long instanceId;

    /** 令牌业务键（UUID） */
    private String tokenKey;

    /** 当前所在节点 */
    private String nodeCode;

    /** ACTIVE/WAIT/CONSUMED/CANCELLED */
    private String status;

    /** 父令牌键；分叉子令牌指向 fork 时被消费的父令牌 */
    private String parentTokenKey;

    /** 分叉子令牌汇合目标 JOIN 节点编码 */
    private String joinNode;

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
