package com.mtfm.deadman.component.process.publish;

/**
 * 流程发布语义变更类型（只增不删）。
 */
public final class FlowDefChangeKinds {

    public static final String NODE_ADDED = "NODE_ADDED";
    public static final String NODE_REMOVED = "NODE_REMOVED";
    public static final String NODE_TYPE_CHANGED = "NODE_TYPE_CHANGED";
    public static final String NODE_NAME_CHANGED = "NODE_NAME_CHANGED";
    public static final String NODE_ASSIGNEE_CHANGED = "NODE_ASSIGNEE_CHANGED";
    public static final String NODE_APPROVE_MODE_CHANGED = "NODE_APPROVE_MODE_CHANGED";
    public static final String NODE_SLA_CHANGED = "NODE_SLA_CHANGED";
    public static final String NODE_CONFIG_CHANGED = "NODE_CONFIG_CHANGED";
    public static final String EDGE_ADDED = "EDGE_ADDED";
    public static final String EDGE_REMOVED = "EDGE_REMOVED";
    public static final String EDGE_CONDITION_CHANGED = "EDGE_CONDITION_CHANGED";
    public static final String EDGE_DEFAULT_CHANGED = "EDGE_DEFAULT_CHANGED";
    public static final String META_TITLE_CHANGED = "META_TITLE_CHANGED";
    public static final String META_CATEGORY_CHANGED = "META_CATEGORY_CHANGED";
    public static final String META_URGENCY_CHANGED = "META_URGENCY_CHANGED";

    private FlowDefChangeKinds() {
    }
}
