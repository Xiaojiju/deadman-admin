package com.mtfm.deadman.component.process.entity;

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
 * 流程定义发布语义变更审计。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@TableName("flow_def_publish_log")
public class FlowDefPublishLog {

    /** 主键 */
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /** 流程定义键 */
    private String defKey;

    /** 本次发布后的定义 ID */
    private Long definitionId;

    /** 上一版本号；首次发布为 0 */
    private Integer fromVersion;

    /** 本次发布版本号 */
    private Integer toVersion;

    /** 操作人用户 ID，可空 */
    private Long actorUserId;

    /** 语义变更 JSON 数组 */
    private String changesJson;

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
