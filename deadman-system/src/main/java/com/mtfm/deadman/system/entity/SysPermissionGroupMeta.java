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
 * 权限组展示元数据。只覆盖名称、图标、排序和可见性，不维护权限码。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@TableName("sys_permission_group_meta")
public class SysPermissionGroupMeta {

    /** 权限组编码，对应权限注册表分组 code */
    @TableId(type = IdType.INPUT)
    private String groupCode;

    /** 展示名称，空则沿用注册表标签 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String label;

    /** 图标名 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String icon;

    /** 排序号，升序 */
    private Integer sortOrder;

    /** 是否展示：0-隐藏，1-显示 */
    private Integer visible;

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
