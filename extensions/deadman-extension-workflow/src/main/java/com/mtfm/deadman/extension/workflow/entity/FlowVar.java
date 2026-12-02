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
 * 流程变量：实例/节点作用域的数据流转载体。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@TableName("flow_var")
public class FlowVar {

    /** 主键 */
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /** 所属实例 */
    private Long instanceId;

    /** 变量键 */
    private String varKey;

    /** 变量值（文本/JSON） */
    private String varValue;

    /** INSTANCE / NODE */
    private String scope;

    /** 节点编码；INSTANCE 作用域为空 */
    private String nodeCode;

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
