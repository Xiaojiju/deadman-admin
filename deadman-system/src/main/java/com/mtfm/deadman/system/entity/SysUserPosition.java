package com.mtfm.deadman.system.entity;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * 用户与职位关联表实体。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@TableName("sys_user_position")
public class SysUserPosition {

    /** 关联主键 */
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /** 用户主键 {@link UserBase#id} */
    private Long userId;

    /** 部门主键 {@link SysDepartment#id}；0 表示不绑定部门的全局职位。 */
    private Long departmentId;

    /** 职位主键 {@link SysPosition#id} */
    private Long positionId;

    /** 任职类型：1-主职，2-兼任 */
    private Integer dutyType;

    /** 生效时间；空表示即刻生效 */
    private LocalDateTime effectiveAt;

    /** 创建时间 */
    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;
}
