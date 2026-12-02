package com.mtfm.deadman.extension.workflow.spi;

import java.util.List;

/**
 * 节点处理器执行结果：只表达「引擎下一步怎么走」。
 */
public sealed interface NodeOutcome {

    /**
     * 继续推进到给定目标节点（单目标串行 / 多目标分叉）。
     *
     * @param targets 下一节点编码列表（非空）
     */
    record Continue(List<String> targets) implements NodeOutcome {
        public Continue {
            if (targets == null || targets.isEmpty()) {
                throw new IllegalArgumentException("Continue.targets 不能为空");
            }
            targets = List.copyOf(targets);
        }
    }

    /**
     * 停靠：已建待办或等待外部事件，结束本轮推进。
     *
     * @param waitKind 等待类型（如 APPROVE / SERVICE / FORK）
     */
    record Parked(String waitKind) implements NodeOutcome {
    }

    /**
     * 终态：实例应完结，由引擎落库与归档。
     */
    record Complete() implements NodeOutcome {
    }
}
