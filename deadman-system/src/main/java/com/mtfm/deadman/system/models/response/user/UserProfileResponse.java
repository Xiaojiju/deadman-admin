package com.mtfm.deadman.system.models.response.user;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import com.mtfm.deadman.system.models.response.org.OrgRefResponse;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 当前登录用户资料（不含内部用户 ID）。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UserProfileResponse {

    /** 用户编码 */
    private String userCode;
    /** 主登录用户名（USERNAME 类型账号标识，未绑定时为 null） */
    private String username;
    /** 用户昵称 */
    private String nickname;
    /** 头像文件 ID（system 模块不依赖文件插件，URL 由上层按需解析） */
    private Long avatarFileId;
    /** 绑定手机号 */
    private String phone;
    /** 主部门 */
    private OrgRefResponse primaryDepartment;
    /** 所属部门列表 */
    private List<OrgRefResponse> departments;
    /** 用户在各部门下的职位绑定 */
    private List<com.mtfm.deadman.system.models.response.org.UserPositionBindingResponse> positionBindings;
    /** 用户状态：0-禁用 1-正常 */
    private Integer status;
    /** 已绑定的登录账号列表（含第三方 OAuth） */
    private List<UserAccountBindingResponse> accounts;
    /** 角色编码列表 */
    private List<String> roleCodes;
    /** 创建时间 */
    private LocalDateTime createTime;
    /** 最后登录时间，从未登录时为 null */
    private LocalDateTime lastLoginTime;
    /** 最后登录节点 IP，从未登录时为 null */
    private String lastLoginIp;
}
