package com.mtfm.deadman.system.models.params.org;

import com.mtfm.deadman.common.page.PageParam;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 职位分页查询：通用分页 + 关键词 / 部门 / 状态 / 范围筛选。
 */
@Data
@EqualsAndHashCode(callSuper = true)
public class PositionPageQuery extends PageParam {

    /** 关键词（匹配职位编码或名称） */
    private String keyword;

    /**
     * 部门筛选：具体部门 ID；不传则不限；
     * 全局职位请配合 {@link #globalOnly} 使用。
     */
    private Long departmentId;

    /** 是否仅查全局职位（department_id IS NULL） */
    private Boolean globalOnly;

    /** 状态：0-停用，1-启用；空表示全部 */
    private Integer status;

    /**
     * 范围：all / global / department；与 globalOnly、departmentId 互补，优先本字段。
     */
    private String scope;
}
