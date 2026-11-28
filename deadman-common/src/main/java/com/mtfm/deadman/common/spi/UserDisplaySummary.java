package com.mtfm.deadman.common.spi;

/**
 * 跨模块用户展示摘要，供通知等业务模块组装列表，避免直接 JOIN 用户与组织表。
 *
 * @param userId                 用户主键
 * @param userCode               对外用户编码
 * @param nickname               昵称
 * @param username               主登录用户名（USERNAME 账号，可能为 null）
 * @param avatarFileId           头像文件 ID
 * @param primaryDepartmentName  主部门名称，未绑定时为 null
 * @param primaryPositionName    主职位名称，未绑定时为 null
 */
public record UserDisplaySummary(
        Long userId,
        String userCode,
        String nickname,
        String username,
        Long avatarFileId,
        String primaryDepartmentName,
        String primaryPositionName) {
}
