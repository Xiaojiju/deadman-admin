package com.mtfm.deadman.system.models.params.user;

import com.mtfm.deadman.common.page.PageParam;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.util.List;

/**
 * 管理端用户列表查询：通用分页 + 业务筛选。
 */
@Data
@EqualsAndHashCode(callSuper = true)
public class UserAdminPageQuery extends PageParam {
    /**
     * 关键词
     */
    private String keyword;
    /**
     * 状态
     */
    private Integer status;
    /**
     * 部门 ID 列表（含选中节点及其子孙时由前端展开传入）；命中任一部门关联即纳入结果。
     */
    private List<Long> departmentIds;
}
