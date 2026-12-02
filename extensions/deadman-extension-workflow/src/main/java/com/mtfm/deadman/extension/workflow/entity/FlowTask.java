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
 * 流程任务实体。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@TableName("flow_task")
public class FlowTask {

    /** 主键 */
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /** 所属实例 ID */
    private Long instanceId;

    /** 节点编码 */
    private String nodeCode;

    /** 节点名称快照 */
    private String nodeName;

    /** 办理人用户 ID */
    private Long assigneeUserId;

    /** 任务种类：APPROVE / CC */
    private String taskKind;

    /** 加签来源任务 ID；空为节点原始待办 */
    private Long sourceTaskId;

    /** 状态：PENDING/APPROVED/REJECTED/CANCELLED/TRANSFERRED/CC_UNREAD/CC_READ/CC_CANCELLED/SKIPPED */
    private String status;

    /** 审批批注 */
    private String commentText;

    /** SLA 截止时间 */
    private LocalDateTime dueTime;

    /** 完成时间 */
    private LocalDateTime completedAt;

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
