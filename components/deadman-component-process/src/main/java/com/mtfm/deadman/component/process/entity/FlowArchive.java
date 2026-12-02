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
 * 流程归档快照实体（只读，写入后不可改语义）。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@TableName("flow_archive")
public class FlowArchive {

    /** 主键 */
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /** 原流程实例 ID */
    private Long instanceId;

    /** 业务流水号 */
    private String bizNo;

    /** 发起时绑定的定义 ID */
    private Long definitionId;

    /** 流程定义键 */
    private String defKey;

    /** 发起时绑定的定义版本 */
    private Integer defVersion;

    /** 终态：COMPLETED/REJECTED */
    private String status;

    /** 发起人用户 ID */
    private Long starterUserId;

    /** 归档快照 Schema 版本 */
    private Integer schemaVersion;

    /** 冻结归档快照 JSON */
    private String snapshotJson;

    /** 归档时间 */
    private LocalDateTime archivedAt;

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
