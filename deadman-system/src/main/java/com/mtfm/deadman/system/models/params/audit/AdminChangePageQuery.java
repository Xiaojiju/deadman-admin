package com.mtfm.deadman.system.models.params.audit;

import java.time.LocalDateTime;

import org.springframework.format.annotation.DateTimeFormat;

import com.mtfm.deadman.common.page.PageParam;

import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 管理端变更审计分页查询。
 */
@Data
@EqualsAndHashCode(callSuper = true)
public class AdminChangePageQuery extends PageParam {

    /**
     * 资源类型：role / department / position 等；空表示全部。
     */
    private String resourceType;

    /**
     * 资源编码（如职位编码），精确匹配。
     */
    private String resourceCode;

    /**
     * 关键词，匹配资源名 / 编码 / 操作人 / 动作。
     */
    private String keyword;

    /**
     * 起始时间（含）。
     */
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME)
    private LocalDateTime fromTime;

    /**
     * 结束时间（含）。
     */
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME)
    private LocalDateTime toTime;
}
