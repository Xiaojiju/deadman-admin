package com.mtfm.deadman.system.domain.role;

import com.mtfm.deadman.system.models.response.role.RoleUserResponse;

import java.util.List;

/**
 * 角色成员读模型：把用户、主用户名、主部门和主职位拼成列表，不写绑定关系。
 */
public interface RoleMemberViewComponent {

    /**
     * 查询角色已绑定的用户。
     *
     * @param roleId 角色 ID
     * @return 角色用户列表，无绑定时为空列表
     */
    List<RoleUserResponse> list(Long roleId);
}
