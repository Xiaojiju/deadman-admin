package com.mtfm.deadman.system.vo.org;

import java.time.LocalDateTime;

/**
 * 部门详情。
 *
 * @param id               部门主键
 * @param parentId         上级部门 ID
 * @param deptCode         部门编码
 * @param deptName         部门名称
 * @param sortOrder        排序号
 * @param status           状态：0-禁用，1-启用
 * @param createTime       创建时间
 * @param updateTime       更新时间
 * @param memberCount      当前关联人数
 * @param kind             部门形态
 * @param category         部门分类，可空
 * @param alias            简称
 * @param englishName      英文名
 * @param description      职责说明
 * @param capacity         编制人数，由管理员录入，可空；不是自动统计
 * @param managerUserId    主管/负责人用户 ID
 * @param manager          主管展示信息，未指定时为 null
 * @param phone            部门电话
 */
public record DepartmentVO(
        Long id,
        Long parentId,
        String deptCode,
        String deptName,
        Integer sortOrder,
        Integer status,
        LocalDateTime createTime,
        LocalDateTime updateTime,
        int memberCount,
        String kind,
        String category,
        String alias,
        String englishName,
        String description,
        Integer capacity,
        Long managerUserId,
        OrgRefVO manager,
        String phone) {
}
