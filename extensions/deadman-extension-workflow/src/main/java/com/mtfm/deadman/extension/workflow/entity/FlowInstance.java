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
 * 流程实例实体。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@TableName("flow_instance")
public class FlowInstance {

    /** 主键 */
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /** 发起时绑定的定义 ID */
    private Long definitionId;

    /** 流程定义键 */
    private String defKey;

    /** 发起时绑定的定义版本 */
    private Integer defVersion;

    /** 业务流水号 */
    private String bizNo;

    /** 状态：RUNNING/COMPLETED/REJECTED/CANCELLED */
    private String status;

    /** 发起人用户 ID */
    private Long starterUserId;

    /** 当前节点编码 */
    private String currentNodeCode;

    /** 业务表单 JSON（不含流转规则） */
    private String formJson;

    /** 发起时间 */
    private LocalDateTime startedAt;

    /** 结束时间 */
    private LocalDateTime endedAt;

    /** 逻辑删除：0-未删除，1-已删除 */
    @TableLogic
    private Integer isDeleted;

    /** 创建时间 */
    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    /** 更新时间 */
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;
}
