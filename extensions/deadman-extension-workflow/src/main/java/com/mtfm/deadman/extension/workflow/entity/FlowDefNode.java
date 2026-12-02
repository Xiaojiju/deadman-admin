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
 * 流程定义节点实体。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@TableName("flow_def_node")
public class FlowDefNode {

    /** 主键 */
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /** 所属流程定义 ID */
    private Long definitionId;

    /** 节点编码（定义内唯一） */
    private String nodeCode;

    /** 节点类型：START/APPROVE/GATEWAY/INCLUSIVE/PARALLEL/JOIN/SERVICE/END */
    private String nodeType;

    /** 节点名称 */
    private String nodeName;

    /** 排序号 */
    private Integer sortOrder;

    /** 审批人类型：USER/ROLE/MANAGER */
    private String assigneeType;

    /** 审批人引用（用户 ID / 角色编码等） */
    private String assigneeRef;

    /** SLA 小时数 */
    private Integer slaHours;

    /** 办理策略：SINGLE/ALL/ANY */
    private String approveMode;

    /** 节点配置 JSON（SERVICE：url/method/timeoutMs） */
    private String configJson;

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
