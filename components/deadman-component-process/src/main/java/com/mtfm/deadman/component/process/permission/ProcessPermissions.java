package com.mtfm.deadman.component.process.permission;

import java.util.List;

import com.mtfm.deadman.common.permission.PermissionGroupDescriptor;
import com.mtfm.deadman.common.permission.PermissionItemDescriptor;

/**
 * 流程中心权限码常量与注册定义。
 */
public final class ProcessPermissions {

    /** 功能集编码 */
    public static final String GROUP_CODE = "process";

    /** 查看流程定义 */
    public static final String DEFINITION_READ = "process:definition:read";
    /** 创建/更新流程草稿 */
    public static final String DEFINITION_WRITE = "process:definition:write";
    /** 发布流程定义 */
    public static final String DEFINITION_PUBLISH = "process:definition:publish";
    /** 发起流程实例 */
    public static final String INSTANCE_START = "process:instance:start";
    /** 查看流程实例 */
    public static final String INSTANCE_READ = "process:instance:read";
    /** 办理流程任务 */
    public static final String TASK_HANDLE = "process:task:handle";
    /** 查看流程归档 */
    public static final String ARCHIVE_READ = "process:archive:read";
    /** 补生成流程归档 */
    public static final String ARCHIVE_WRITE = "process:archive:write";
    /** 查看出站队列 */
    public static final String OUTBOX_READ = "process:outbox:read";
    /** 出站重投/跳过 */
    public static final String OUTBOX_OPERATE = "process:outbox:operate";

    private ProcessPermissions() {
    }

    /**
     * 流程中心权限组定义。
     *
     * @return 权限组
     */
    public static List<PermissionGroupDescriptor> permissionGroups() {
        return List.of(new PermissionGroupDescriptor(
                GROUP_CODE,
                "流程中心",
                List.of(
                        new PermissionItemDescriptor(DEFINITION_READ, "查看流程定义"),
                        new PermissionItemDescriptor(DEFINITION_WRITE, "编辑流程草稿"),
                        new PermissionItemDescriptor(DEFINITION_PUBLISH, "发布流程定义"),
                        new PermissionItemDescriptor(INSTANCE_START, "发起流程实例"),
                        new PermissionItemDescriptor(INSTANCE_READ, "查看流程实例"),
                        new PermissionItemDescriptor(TASK_HANDLE, "办理流程任务"),
                        new PermissionItemDescriptor(ARCHIVE_READ, "查看流程归档"),
                        new PermissionItemDescriptor(ARCHIVE_WRITE, "补生成流程归档"),
                        new PermissionItemDescriptor(OUTBOX_READ, "查看出站队列"),
                        new PermissionItemDescriptor(OUTBOX_OPERATE, "出站重投与跳过"))));
    }
}
