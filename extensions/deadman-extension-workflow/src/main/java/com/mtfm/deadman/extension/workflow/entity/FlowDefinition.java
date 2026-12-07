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
 * 流程定义主表实体。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@TableName("flow_definition")
public class FlowDefinition {

    /** 主键 */
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /** 流程定义键（同键多版本） */
    private String defKey;

    /** 版本号，草稿为 0，发布后从 1 递增 */
    private Integer version;

    /** 状态：DRAFT/PUBLISHED/DEPRECATED */
    private String status;

    /** 流程标题 */
    private String title;

    /** 分类 */
    private String category;

    /** 紧急度 */
    private String urgency;

    /** 画布 DSL 快照（不参与引擎流转） */
    private String dslJson;

    /** 表单编排 Schema JSON（字段 label/key/控件/系统控件，不参与引擎流转） */
    private String formSchemaJson;

    /** 发布时间 */
    private LocalDateTime publishedAt;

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
