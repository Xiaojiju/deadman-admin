package com.mtfm.deadman.plugin.file.permission;

import java.util.List;

import com.mtfm.deadman.common.permission.PermissionGroupDescriptor;
import com.mtfm.deadman.common.permission.PermissionItemDescriptor;

/**
 * 文件管理权限码常量与注册定义（各操作独立权限，不合并）。
 */
public final class FilePermissions {

    /** 功能集编码 */
    public static final String GROUP_CODE = "file";

    /** 查看文件列表与目录 */
    public static final String READ = "file:read";
    /** 上传文件 */
    public static final String UPLOAD = "file:upload";
    /** 下载文件 */
    public static final String DOWNLOAD = "file:download";
    /** 在线预览文件 */
    public static final String PREVIEW = "file:preview";
    /** 删除文件 */
    public static final String DELETE = "file:delete";
    /** 设置文件访问策略 */
    public static final String POLICY_UPDATE = "file:policy:update";
    /** 新建文件夹 */
    public static final String DIRECTORY_CREATE = "file:directory:create";
    /** 编辑文件夹 */
    public static final String DIRECTORY_UPDATE = "file:directory:update";
    /** 删除自定义文件夹 */
    public static final String DIRECTORY_DELETE = "file:directory:delete";

    private FilePermissions() {
    }

    /**
     * 文件管理权限组定义。
     *
     * @return 权限组
     */
    public static List<PermissionGroupDescriptor> permissionGroups() {
        return List.of(new PermissionGroupDescriptor(
                GROUP_CODE,
                "文件管理",
                List.of(
                        new PermissionItemDescriptor(READ, "查看文件列表与目录"),
                        new PermissionItemDescriptor(UPLOAD, "上传文件"),
                        new PermissionItemDescriptor(DOWNLOAD, "下载文件"),
                        new PermissionItemDescriptor(PREVIEW, "预览文件"),
                        new PermissionItemDescriptor(DELETE, "删除文件"),
                        new PermissionItemDescriptor(POLICY_UPDATE, "设置文件访问策略"),
                        new PermissionItemDescriptor(DIRECTORY_CREATE, "新建文件夹"),
                        new PermissionItemDescriptor(DIRECTORY_UPDATE, "编辑文件夹"),
                        new PermissionItemDescriptor(DIRECTORY_DELETE, "删除文件夹"))));
    }
}
