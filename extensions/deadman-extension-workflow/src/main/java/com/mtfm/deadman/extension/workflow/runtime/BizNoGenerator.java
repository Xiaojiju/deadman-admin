package com.mtfm.deadman.extension.workflow.runtime;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.concurrent.ThreadLocalRandom;

import org.springframework.stereotype.Component;

/**
 * 流程业务号生成器。
 */
@Component
public class BizNoGenerator {

    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("yyyyMMddHHmmss");

    /**
     * 生成业务流水号。
     *
     * @return 业务号
     */
    public String next() {
        int suffix = ThreadLocalRandom.current().nextInt(1000, 9999);
        return "REQ-" + LocalDateTime.now().format(TIME) + "-" + suffix;
    }
}
