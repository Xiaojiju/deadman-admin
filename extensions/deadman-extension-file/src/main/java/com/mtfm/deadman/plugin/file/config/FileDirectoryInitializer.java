package com.mtfm.deadman.plugin.file.config;

import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import com.mtfm.deadman.plugin.file.service.FileDirectoryService;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * 启动时种子系统默认目录，并把目录编码同步进 bizType 注册表。
 */
@Slf4j
@Component
@Order(50)
@RequiredArgsConstructor
public class FileDirectoryInitializer implements ApplicationRunner {

    private final FileDirectoryService fileDirectoryService;

    /**
     * 应用启动后初始化目录。
     *
     * @param args 启动参数
     */
    @Override
    public void run(ApplicationArguments args) {
        try {
            fileDirectoryService.ensureSystemDirectoriesAndRegister();
        } catch (RuntimeException ex) {
            // 测试或未建表环境不阻断启动，仅记录
            log.warn("文件目录初始化跳过：{}", ex.getMessage());
        }
    }
}
