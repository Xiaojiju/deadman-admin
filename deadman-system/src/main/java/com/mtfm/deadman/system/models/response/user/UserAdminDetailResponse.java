package com.mtfm.deadman.system.models.response.user;

import com.mtfm.deadman.system.models.response.org.OrgRefResponse;
import com.mtfm.deadman.system.models.response.org.UserPositionBindingResponse;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 管理端用户详情。
 *
 * @param id                用户 ID
 * @param userCode          用户编码
 * @param username          主登录用户名
 * @param nickname          昵称
 * @param avatarFileId      头像文件 ID
 * @param phone             绑定手机号
 * @param primaryDepartment 主部门
 * @param departments       所属部门列表
 * @param positionBindings  职位绑定列表
 * @param status            用户状态：0-禁用，1-正常
 * @param roles             角色引用列表（含 id/编码/名称，服务端已拼接）
 * @param roleCodes         角色编码列表（与 roles.code 一致，便于兼容）
 * @param createTime        创建时间
 * @param updateTime        更新时间
 * @param lastLoginTime     最后登录时间，从未登录时为 null
 * @param lastLoginIp       最后登录节点 IP，从未登录时为 null
 */
public record UserAdminDetailResponse(
    Long id,
    String userCode,
    String username,
    String nickname,
    Long avatarFileId,
    String phone,
    OrgRefResponse primaryDepartment,
    List<OrgRefResponse> departments,
    List<UserPositionBindingResponse> positionBindings,
    Integer status,
    List<OrgRefResponse> roles,
    List<String> roleCodes,
    LocalDateTime createTime,
    LocalDateTime updateTime,
    LocalDateTime lastLoginTime,
    String lastLoginIp) {
}
