package com.mtfm.deadman.system.models.params.role;

import com.mtfm.deadman.common.page.PageParam;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 角色分页查询：通用分页 + 关键词 / 状态筛选。
 */
@Data
@EqualsAndHashCode(callSuper = true)
public class RolePageQuery extends PageParam {

    /** 关键词（匹配角色编码或名称） */
    private String keyword;

    /** 状态：0-停用，1-启用；空表示全部 */
    private Integer status;
}
