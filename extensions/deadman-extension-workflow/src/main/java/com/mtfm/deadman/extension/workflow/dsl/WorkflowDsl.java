package com.mtfm.deadman.extension.workflow.dsl;

import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * 流程画布规范 DSL（引擎转换器唯一输入；不参与运行时流转）。
 *
 * @param meta  流程元信息
 * @param nodes 节点列表
 * @param edges 连线列表
 */
public record WorkflowDsl(
        @NotNull @Valid WorkflowDslMeta meta,
        @NotEmpty @Valid List<WorkflowDslNode> nodes,
        @NotEmpty @Valid List<WorkflowDslEdge> edges) {

    /**
     * 流程元信息。
     *
     * @param title          标题
     * @param category       分类
     * @param urgency        紧急度
     * @param defKey         定义键；创建时可空，由服务生成
     * @param dslVersion     画布 DSL 规范版本（可空，缺省按遗留兼容升级）
     * @param startScopeType 适用发起范围：ALL / DEPT / POSITION / USER
     * @param startScopeRefs 发起范围引用（部门/岗位/用户 ID，逗号分隔）
     */
    public record WorkflowDslMeta(
            @NotBlank @Size(max = 128) String title,
            @Size(max = 64) String category,
            @Size(max = 32) String urgency,
            @Size(max = 64) String defKey,
            Integer dslVersion,
            @Size(max = 32) String startScopeType,
            @Size(max = 2000) String startScopeRefs) {

        /**
         * 兼容未声明发起范围的元信息。
         */
        public WorkflowDslMeta(String title, String category, String urgency, String defKey, Integer dslVersion) {
            this(title, category, urgency, defKey, dslVersion, null, null);
        }

        /**
         * 兼容未声明 dslVersion / 发起范围的元信息。
         */
        public WorkflowDslMeta(String title, String category, String urgency, String defKey) {
            this(title, category, urgency, defKey, null, null, null);
        }
    }

    /**
     * DSL 节点。
     *
     * @param code         节点编码
     * @param type         节点类型 START/APPROVE/GATEWAY/INCLUSIVE/PARALLEL/JOIN/SERVICE/CC/END
     * @param name         节点名称
     * @param assigneeType 审批人类型（APPROVE 必填）
     * @param assigneeRef  审批人引用（APPROVE 必填；USER 多 ID 可用逗号分隔）
     * @param slaHours     SLA 小时数
     * @param approveMode  办理策略 SINGLE/ALL/ANY（可空，默认 SINGLE）
     * @param config       节点配置 JSON（SERVICE：url/method；APPROVE：rejectTargets 退回白名单）
     */
    public record WorkflowDslNode(
            @NotBlank @Size(max = 64) String code,
            @NotBlank @Size(max = 32) String type,
            @NotBlank @Size(max = 128) String name,
            @Size(max = 32) String assigneeType,
            @Size(max = 128) String assigneeRef,
            Integer slaHours,
            @Size(max = 16) String approveMode,
            String config) {

        /**
         * 兼容未声明 approveMode/config 的节点。
         */
        public WorkflowDslNode(
                String code,
                String type,
                String name,
                String assigneeType,
                String assigneeRef,
                Integer slaHours) {
            this(code, type, name, assigneeType, assigneeRef, slaHours, null, null);
        }

        /**
         * 兼容未声明 config 的节点。
         */
        public WorkflowDslNode(
                String code,
                String type,
                String name,
                String assigneeType,
                String assigneeRef,
                Integer slaHours,
                String approveMode) {
            this(code, type, name, assigneeType, assigneeRef, slaHours, approveMode, null);
        }
    }

    /**
     * DSL 连线。
     *
     * @param from          起始节点编码
     * @param to            目标节点编码
     * @param conditionExpr 网关出边条件（SpEL，可空）
     * @param defaultEdge   是否默认边（GATEWAY 出边中恰好一条为 true）
     */
    public record WorkflowDslEdge(
            @NotBlank @Size(max = 64) String from,
            @NotBlank @Size(max = 64) String to,
            @Size(max = 512) String conditionExpr,
            Boolean defaultEdge) {

        /**
         * 兼容仅 from/to 的串行边。
         *
         * @param from 起点
         * @param to   终点
         */
        public WorkflowDslEdge(String from, String to) {
            this(from, to, null, null);
        }
    }
}
