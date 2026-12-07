package com.mtfm.deadman.extension.workflow.support;

/**
 * 流程引擎业务码。文案键为 result.WORKFLOW_*。
 */
public final class WorkflowErrorCodes {

    /** 流程定义不存在 */
    public static final int WORKFLOW_DEFINITION_NOT_FOUND = 14701;
    /** 仅草稿可编辑 */
    public static final int WORKFLOW_DEFINITION_NOT_DRAFT = 14702;
    /** DSL 校验失败 */
    public static final int WORKFLOW_DSL_INVALID = 14703;
    /** 无已发布版本可发起 */
    public static final int WORKFLOW_NO_PUBLISHED_VERSION = 14704;
    /** 流程实例不存在 */
    public static final int WORKFLOW_INSTANCE_NOT_FOUND = 14705;
    /** 任务不存在 */
    public static final int WORKFLOW_TASK_NOT_FOUND = 14706;
    /** 任务状态不允许办理 */
    public static final int WORKFLOW_TASK_NOT_PENDING = 14707;
    /** 非办理人不可操作 */
    public static final int WORKFLOW_TASK_ASSIGNEE_MISMATCH = 14708;
    /** 审批人解析失败 */
    public static final int WORKFLOW_ASSIGNEE_RESOLVE_FAILED = 14709;
    /** 审批人类型暂不支持 */
    public static final int WORKFLOW_ASSIGNEE_TYPE_UNSUPPORTED = 14710;
    /** 决策值非法 */
    public static final int WORKFLOW_DECISION_INVALID = 14711;
    /** 流程拓扑非法（运行时） */
    public static final int WORKFLOW_TOPOLOGY_INVALID = 14712;
    /** 归档不存在 */
    public static final int WORKFLOW_ARCHIVE_NOT_FOUND = 14713;
    /** 非终态实例不可归档 */
    public static final int WORKFLOW_ARCHIVE_INSTANCE_NOT_ENDED = 14714;
    /** 网关条件非法或求值失败 */
    public static final int WORKFLOW_GATEWAY_CONDITION_INVALID = 14715;
    /** 归档 Schema 版本不支持或损坏 */
    public static final int WORKFLOW_ARCHIVE_SCHEMA_UNSUPPORTED = 14716;
    /** 转办目标非法（空、自转、同节点已有待办等） */
    public static final int WORKFLOW_TRANSFER_TARGET_INVALID = 14717;
    /** 抄送目标非法（空、自抄、列表为空等） */
    public static final int WORKFLOW_CC_TARGET_INVALID = 14718;
    /** 非抄送任务或状态不允许已阅 */
    public static final int WORKFLOW_CC_TASK_INVALID = 14719;
    /** 加签目标非法（空、自签、或签节点、同节点已有待办等） */
    public static final int WORKFLOW_ADD_SIGN_TARGET_INVALID = 14720;
    /** 服务节点 Webhook 调用失败 */
    public static final int WORKFLOW_SERVICE_INVOKE_FAILED = 14721;
    /** 节点类型无对应处理器 */
    public static final int WORKFLOW_NODE_TYPE_UNSUPPORTED = 14722;
    /** 实例非运行中（不可唤醒服务节点等） */
    public static final int WORKFLOW_INSTANCE_NOT_RUNNING = 14723;
    /** 任务动作类型不支持 */
    public static final int WORKFLOW_TASK_ACTION_UNSUPPORTED = 14724;
    /** 缺少可消费的 WAIT 令牌（重复推进/幂等冲突） */
    public static final int WORKFLOW_TOKEN_MISSING = 14725;
    /** 出站记录不存在 */
    public static final int WORKFLOW_OUTBOX_NOT_FOUND = 14726;
    /** 出站状态不允许当前运维操作 */
    public static final int WORKFLOW_OUTBOX_INVALID = 14727;
    /** 退回目标不在白名单或拓扑上不可达 */
    public static final int WORKFLOW_REJECT_TARGET_INVALID = 14728;

    /** 当前用户不在流程适用发起范围内 */
    public static final int WORKFLOW_START_SCOPE_DENIED = 14729;

    /** 定义已被流程实例引用，不能删除 */
    public static final int WORKFLOW_DEFINITION_IN_USE = 14730;

    /** 仅已发布版本可以下线 */
    public static final int WORKFLOW_DEFINITION_NOT_PUBLISHED = 14731;

    /** 下线时没有可承接的已发布版本 */
    public static final int WORKFLOW_DEPRECATE_NO_TARGET = 14732;

    /** 在途节点与迁移目标拓扑不兼容 */
    public static final int WORKFLOW_DEPRECATE_INCOMPATIBLE = 14733;

    /** 下线策略不是 SMOOTH / MIGRATE */
    public static final int WORKFLOW_DEPRECATE_STRATEGY_INVALID = 14734;

    private WorkflowErrorCodes() {
    }
}
