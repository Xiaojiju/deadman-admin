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
 * 流程定义连线实体。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@TableName("flow_def_edge")
public class FlowDefEdge {

    /** 主键 */
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /** 所属流程定义 ID */
    private Long definitionId;

    /** 起始节点编码 */
    private String fromNode;

    /** 目标节点编码 */
    private String toNode;

    /** 同起点多边时的排序 */
    private Integer sortOrder;

    /** 互斥网关出边条件（SpEL，变量 form） */
    private String conditionExpr;

    /** 是否默认边：1-是，0-否 */
    private Integer isDefault;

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
