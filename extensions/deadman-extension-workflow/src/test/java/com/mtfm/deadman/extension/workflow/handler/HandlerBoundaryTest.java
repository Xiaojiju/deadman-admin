package com.mtfm.deadman.extension.workflow.handler;

import static org.junit.jupiter.api.Assertions.assertFalse;

import java.lang.reflect.Field;
import java.util.Set;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.config.BeanDefinition;
import org.springframework.context.annotation.ClassPathScanningCandidateComponentProvider;
import org.springframework.core.type.filter.AssignableTypeFilter;

import com.mtfm.deadman.extension.workflow.spi.NodeHandler;

/**
 * 架构护栏：handler 不得直接依赖 Mapper（任务/实例状态写入应收口到引擎或 TaskService）。
 */
class HandlerBoundaryTest {

    private static final String HANDLER_PACKAGE = "com.mtfm.deadman.extension.workflow.handler";

    @Test
    void handlersMustNotDependOnMapper() throws Exception {
        ClassPathScanningCandidateComponentProvider scanner =
                new ClassPathScanningCandidateComponentProvider(false);
        scanner.addIncludeFilter(new AssignableTypeFilter(NodeHandler.class));
        Set<BeanDefinition> defs = scanner.findCandidateComponents(HANDLER_PACKAGE);
        assertFalse(defs.isEmpty(), "未扫描到 NodeHandler 实现");
        for (BeanDefinition def : defs) {
            Class<?> type = Class.forName(def.getBeanClassName());
            for (Field field : type.getDeclaredFields()) {
                String simple = field.getType().getSimpleName();
                assertFalse(
                        simple.endsWith("Mapper"),
                        type.getSimpleName() + "." + field.getName() + " 违反 handler 边界（禁止依赖 Mapper）");
            }
        }
    }
}
