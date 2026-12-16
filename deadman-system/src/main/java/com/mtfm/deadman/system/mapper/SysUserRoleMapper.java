package com.mtfm.deadman.system.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.mtfm.deadman.system.entity.SysUserRole;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/**
 * 用户角色关联 Mapper。
 */
@Mapper
public interface SysUserRoleMapper extends BaseMapper<SysUserRole> {

    /**
     * 查询用户绑定的角色编码列表。
     *
     * @param userId 用户 ID
     * @return 角色编码列表
     */
    @Select("""
            SELECT DISTINCT r.role_code
            FROM sys_user_role ur
            INNER JOIN sys_role r ON ur.role_id = r.id AND r.is_deleted = 0 AND r.status = 1
            WHERE ur.user_id = #{userId}
            """)
    List<String> selectRoleCodesByUserId(@Param("userId") Long userId);

    /**
     * 批量查询多个用户的角色（含 id/编码/名称，供列表 VO 服务端拼接）。
     *
     * @param userIds 用户 ID 列表
     * @return 用户角色行
     */
    @Select("""
            <script>
            SELECT ur.user_id AS userId, r.id AS roleId, r.role_code AS roleCode, r.role_name AS roleName
            FROM sys_user_role ur
            INNER JOIN sys_role r ON ur.role_id = r.id AND r.is_deleted = 0 AND r.status = 1
            WHERE ur.user_id IN
            <foreach collection='userIds' item='userId' open='(' separator=',' close=')'>
              #{userId}
            </foreach>
            ORDER BY ur.user_id ASC, r.role_code ASC
            </script>
            """)
    List<UserRoleRow> selectRolesByUserIds(@Param("userIds") List<Long> userIds);

    /**
     * 统计拥有指定角色编码的用户数（去重 user_id）。
     *
     * @param roleCode 角色编码
     * @return 用户数
     */
    @Select("""
            SELECT COUNT(DISTINCT ur.user_id)
            FROM sys_user_role ur
            INNER JOIN sys_role r ON ur.role_id = r.id AND r.is_deleted = 0
            WHERE r.role_code = #{roleCode}
            """)
    long countUsersByRoleCode(@Param("roleCode") String roleCode);

    /**
     * 一次查询各角色的有效账号数量，避免角色列表逐行查库。
     * @return 角色账号数量行
     */
    @Select("""
            SELECT ur.role_id AS roleId, COUNT(DISTINCT ur.user_id) AS userCount
            FROM sys_user_role ur
            INNER JOIN user_base u ON u.id = ur.user_id AND u.is_deleted = 0
            GROUP BY ur.role_id
            """)
    List<RoleUserCountRow> countUsersByRoles();

    /**
     * 角色账号数量。
     * @param roleId 角色 ID
     * @param userCount 未删除的关联账号数
     */
    record RoleUserCountRow(Long roleId, long userCount) {
    }

    /**
     * 用户角色查询行（含展示所需名称）。
     *
     * @param userId   用户 ID
     * @param roleId   角色 ID
     * @param roleCode 角色编码
     * @param roleName 角色名称
     */
    record UserRoleRow(Long userId, Long roleId, String roleCode, String roleName) {
    }
}
