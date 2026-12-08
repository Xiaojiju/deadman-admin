package com.mtfm.deadman.plugin.file.models.request;

import java.util.List;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * 新建文件目录请求。
 *
 * @param parentId               上级目录 ID；为空表示挂在根级（全部文件下）
 * @param dirName                文件夹名称，最多 64 字符
 * @param remark                 用途说明（可选）
 * @param policyMode             权限策略：INHERIT（继承上级）或 CUSTOM（自定义）
 * @param accessLevel            自定义密级 L1–L4；policyMode=CUSTOM 时必填
 * @param allowedDepartmentIds   L3 指定部门 ID 列表（CUSTOM + L3 时必填至少一个）
 * @param allowedRoleIds         L4 指定角色 ID 列表（CUSTOM + L4 时必填至少一个）
 * @param inheritWatermark       新建文件是否默认继承动态水印与操作审计
 */
public record CreateFileDirectoryRequest(
        Long parentId,
        @NotBlank(message = "文件夹名称不能为空")
        @Size(max = 64, message = "文件夹名称最多 64 个字符")
        String dirName,
        @Size(max = 512, message = "目录备注最多 512 个字符")
        String remark,
        @NotBlank(message = "权限策略不能为空")
        @Pattern(regexp = "INHERIT|CUSTOM", message = "权限策略仅支持 INHERIT 或 CUSTOM")
        String policyMode,
        @Pattern(regexp = "L[1-4]", message = "访问权限层级仅支持 L1–L4")
        String accessLevel,
        List<Long> allowedDepartmentIds,
        List<Long> allowedRoleIds,
        Boolean inheritWatermark) {
}
