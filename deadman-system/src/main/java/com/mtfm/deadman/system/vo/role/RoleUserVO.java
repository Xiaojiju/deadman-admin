package com.mtfm.deadman.system.vo.role;

import java.time.LocalDateTime;

/**
 * 角色已绑定用户项。
 *
 * @param userId         用户 ID
 * @param userCode       用户编码
 * @param username       主登录用户名（无 USERNAME 账号时为 null）
 * @param nickname       昵称
 * @param avatarFileId   头像文件 ID
 * @param departmentName 主部门名称
 * @param positionName   主职位名称
 * @param status         用户状态
 * @param assignedAt     角色绑定时间（sys_user_role.create_time）
 */
public record RoleUserVO(
        Long userId,
        String userCode,
        String username,
        String nickname,
        Long avatarFileId,
        String departmentName,
        String positionName,
        Integer status,
        LocalDateTime assignedAt) {
}
