package com.mtfm.deadman.system.vo.user;

import com.mtfm.deadman.system.vo.org.OrgRefVO;
import com.mtfm.deadman.system.vo.org.UserPositionBindingVO;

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
 * @param roleCodes         角色编码列表
 * @param createTime        创建时间
 * @param updateTime        更新时间
 * @param lastLoginTime     最后登录时间，从未登录时为 null
 * @param lastLoginIp       最后登录节点 IP，从未登录时为 null
 */
public record UserAdminDetailVO(
        Long id,
        String userCode,
        String username,
        String nickname,
        Long avatarFileId,
        String phone,
        OrgRefVO primaryDepartment,
        List<OrgRefVO> departments,
        List<UserPositionBindingVO> positionBindings,
        Integer status,
        List<String> roleCodes,
        LocalDateTime createTime,
        LocalDateTime updateTime,
        LocalDateTime lastLoginTime,
        String lastLoginIp) {
}
