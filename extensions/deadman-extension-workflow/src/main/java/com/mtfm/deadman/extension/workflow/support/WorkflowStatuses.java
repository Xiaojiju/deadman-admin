package com.mtfm.deadman.extension.workflow.support;

/**
 * 流程引擎状态与类型常量。
 */
public final class WorkflowStatuses {

    public static final String DEF_DRAFT = "DRAFT";
    public static final String DEF_PUBLISHED = "PUBLISHED";
    public static final String DEF_DEPRECATED = "DEPRECATED";

    public static final String NODE_START = "START";
    public static final String NODE_APPROVE = "APPROVE";
    public static final String NODE_GATEWAY = "GATEWAY";
    /** 并行分叉（出边全部激活） */
    public static final String NODE_PARALLEL = "PARALLEL";
    /** 包含网关：命中的条件边全部激活；皆未命中则走默认边 */
    public static final String NODE_INCLUSIVE = "INCLUSIVE";
    /** 并行/包含汇合（激活分支办结后继续） */
    public static final String NODE_JOIN = "JOIN";
    /** 服务节点：出站入队后停靠，调度成功后再推进 */
    public static final String NODE_SERVICE = "SERVICE";
    /** 抄送节点：创建知会任务后立即沿出边继续，不阻塞审批 */
    public static final String NODE_CC = "CC";
    /** SERVICE 节点响应变量键（NODE 作用域） */
    public static final String VAR_KEY_SERVICE_RESPONSE = "serviceResponse";
    public static final String NODE_END = "END";

    public static final String ASSIGNEE_USER = "USER";
    public static final String ASSIGNEE_ROLE = "ROLE";
    public static final String ASSIGNEE_MANAGER = "MANAGER";

    /** MANAGER 审批人锚点：按发起人所属部门解析主管 */
    public static final String MANAGER_REF_STARTER = "STARTER";

    /**
     * 发起表单约定字段：发起部门 ID。
     * <p>前端发起时写入；MANAGER 解析优先读此键，其次主部门。
     */
    public static final String FORM_STARTER_DEPARTMENT_ID = "__starterDepartmentId";

    /** 单人办理（取解析结果第一人） */
    public static final String APPROVE_MODE_SINGLE = "SINGLE";
    /** 会签：全员通过后推进 */
    public static final String APPROVE_MODE_ALL = "ALL";
    /** 或签：任一通过即推进并取消其余待办 */
    public static final String APPROVE_MODE_ANY = "ANY";

    public static final String INSTANCE_RUNNING = "RUNNING";
    public static final String INSTANCE_COMPLETED = "COMPLETED";
    public static final String INSTANCE_REJECTED = "REJECTED";
    public static final String INSTANCE_CANCELLED = "CANCELLED";

    public static final String TASK_PENDING = "PENDING";
    public static final String TASK_APPROVED = "APPROVED";
    public static final String TASK_REJECTED = "REJECTED";
    public static final String TASK_CANCELLED = "CANCELLED";
    /** 已转办给他人（原任务留痕，不推进节点） */
    public static final String TASK_TRANSFERRED = "TRANSFERRED";
    /** 抄送未阅 */
    public static final String TASK_CC_UNREAD = "CC_UNREAD";
    /** 抄送已阅 */
    public static final String TASK_CC_READ = "CC_READ";
    /** 抄送因实例终止/退回而取消 */
    public static final String TASK_CC_CANCELLED = "CC_CANCELLED";

    /** 审批办理任务 */
    public static final String TASK_KIND_APPROVE = "APPROVE";
    /** 抄送知会任务（不参与推进） */
    public static final String TASK_KIND_CC = "CC";

    public static final String DECISION_APPROVED = "APPROVED";
    public static final String DECISION_REJECTED = "REJECTED";

    /** 令牌：可推进 */
    public static final String TOKEN_ACTIVE = "ACTIVE";
    /** 令牌：等待人工/外部 */
    public static final String TOKEN_WAIT = "WAIT";
    /** 令牌：已消费 */
    public static final String TOKEN_CONSUMED = "CONSUMED";
    /** 令牌：已取消 */
    public static final String TOKEN_CANCELLED = "CANCELLED";

    /** 变量作用域：实例级 */
    public static final String VAR_SCOPE_INSTANCE = "INSTANCE";
    /** 变量作用域：节点级 */
    public static final String VAR_SCOPE_NODE = "NODE";
    /** 发起表单变量键（INSTANCE 作用域，值为 JSON） */
    public static final String VAR_KEY_FORM = "form";

    /** 出站队列：待发送 */
    public static final String OUTBOX_QUEUED = "QUEUED";
    /** 出站队列：发送中 */
    public static final String OUTBOX_RUNNING = "RUNNING";
    /** 出站队列：成功 */
    public static final String OUTBOX_SUCCEEDED = "SUCCEEDED";
    /** 出站队列：失败（不再重试） */
    public static final String OUTBOX_FAILED = "FAILED";
    /** 出站队列：人工跳过 */
    public static final String OUTBOX_SKIPPED = "SKIPPED";
    /** 出站队列：实例驳回/退回时作废 */
    public static final String OUTBOX_CANCELLED = "CANCELLED";

    /** 条件变量命名空间：表单 */
    public static final String VAR_NS_FORM = "form";
    /** 条件变量命名空间：实例变量（含 outputAs） */
    public static final String VAR_NS_VARS = "vars";
    /** 条件变量命名空间：节点响应 */
    public static final String VAR_NS_NODES = "nodes";

    /** 系统留痕任务（如出站跳过审计） */
    public static final String TASK_KIND_SYSTEM = "SYSTEM";
    /** 系统任务：已跳过 */
    public static final String TASK_SKIPPED = "SKIPPED";

    /** 任务动作：转办 */
    public static final String TASK_ACTION_TRANSFER = "TRANSFER";
    /** 任务动作：抄送 */
    public static final String TASK_ACTION_CC = "CC";
    /** 任务动作：加签 */
    public static final String TASK_ACTION_ADD_SIGN = "ADD_SIGN";

    private WorkflowStatuses() {
    }
}
