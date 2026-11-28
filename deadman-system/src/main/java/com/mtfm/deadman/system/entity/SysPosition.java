package com.mtfm.deadman.system.entity;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.FieldStrategy;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * 职位表实体。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@TableName("sys_position")
public class SysPosition {

    /** 职位主键 */
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /** 所属部门 ID，NULL 表示全局职位 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private Long departmentId;

    /** 职位编码 */
    private String positionCode;

    /** 职位名称 */
    private String positionName;

    /** 职级/职级序列，格式为 P/M/O/S + 1–9，例如 P3；更新时空白表示清空 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String grade;

    /** 编制人数，由管理员录入，可空 */
    private Integer capacity;

    /** 职责说明 */
    private String description;

    /** 排序号，升序 */
    private Integer sortOrder;

    /** 状态：0-禁用，1-启用 */
    private Integer status;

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
