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
 * 组织部门表实体。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@TableName("sys_department")
public class SysDepartment {

    /** 部门主键 */
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /** 上级部门 ID，NULL 表示根部门 */
    private Long parentId;

    /** 部门编码 */
    private String deptCode;

    /** 部门名称 */
    private String deptName;

    /** 部门形态：department-部门，group-业务组 */
    private String kind;

    /** 部门分类，可空；无统一口径时不用于计算产研占比 */
    private String category;

    /** 部门简称 */
    private String alias;

    /** 部门英文名 */
    private String englishName;

    /** 职责说明 */
    private String description;

    /** 编制人数，由管理员录入，可空 */
    private Integer capacity;

    /** 主管/负责人用户 ID，空表示未指定 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private Long managerUserId;

    /** 部门电话 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String phone;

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
