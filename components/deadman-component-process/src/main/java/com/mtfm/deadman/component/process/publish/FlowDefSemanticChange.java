package com.mtfm.deadman.component.process.publish;

/**
 * 单条语义变更。
 *
 * @param kind    变更类型，见 {@link FlowDefChangeKinds}
 * @param target  目标编码（节点 code / 边 from->to / meta 字段）
 * @param before  变更前值（可空）
 * @param after   变更后值（可空）
 */
public record FlowDefSemanticChange(String kind, String target, String before, String after) {
}
