package com.mtfm.deadman.plugin.file.entity;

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
 * 文件目录节点。系统内置目录不可删除；自定义目录可新增与删除。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@TableName("plugin_file_directory")
public class FileDirectory {

    /** 主键 */
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /** 目录编码（同时作为文件 bizType） */
    private String dirCode;

    /** 目录显示名称 */
    private String dirName;

    /** 上级目录 ID，空表示挂在根级 */
    private Long parentId;

    /** 用途说明 */
    private String remark;

    /** 系统内置：1-不可删除，0-可删除 */
    private Integer systemBuiltin;

    /** 权限策略模式：INHERIT / CUSTOM */
    private String policyMode;

    /** 自定义密级 L1–L4；继承模式下可为空 */
    private String accessLevel;

    /** L3 允许部门 ID 列表（逗号分隔） */
    private String allowedDepartmentIds;

    /** L4 允许角色 ID 列表（逗号分隔） */
    private String allowedRoleIds;

    /** 新建文件是否默认继承水印与审计：1-是，0-否 */
    private Integer inheritWatermark;

    /** 同级排序号 */
    private Integer sortOrder;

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
