package com.mtfm.deadman.extension.workflow.spi;

/**
 * 一次推进过程中的执行作用域（令牌指针；变量通过 FlowVarService 读写）。
 */
public class ExecutionScope {

    /** 当前 ACTIVE 令牌业务键；分叉后可能为空直至汇合重生 */
    private String activeTokenKey;

    /**
     * @return 当前 ACTIVE 令牌键
     */
    public String getActiveTokenKey() {
        return activeTokenKey;
    }

    /**
     * @param activeTokenKey 令牌键
     */
    public void setActiveTokenKey(String activeTokenKey) {
        this.activeTokenKey = activeTokenKey;
    }
}
