package com.mtfm.deadman.system.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.mtfm.deadman.common.page.PageParam;
import com.mtfm.deadman.common.page.PageResponse;
import com.mtfm.deadman.system.entity.SysAdminChange;
import com.mtfm.deadman.system.mapper.SysAdminChangeMapper;
import com.mtfm.deadman.system.models.params.audit.AdminChangePageQuery;
import com.mtfm.deadman.system.models.response.audit.AdminChangeResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
import tools.jackson.databind.json.JsonMapper;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 管理端变更审计写入与查询。
 */
@Service
@RequiredArgsConstructor
public class AdminChangeLog {
    private final SysAdminChangeMapper mapper;
    private final JsonMapper jsonMapper;

    /**
     * 单条变更明细。
     *
     * @param kind 变更种类
     * @param text 变更说明
     */
    public record Change(String kind, String text) {
    }

    /**
     * 写入一条审计记录；changes 为空时忽略。
     *
     * @param type    资源类型
     * @param name    资源名称
     * @param code    资源编码
     * @param action  动作
     * @param changes 变更明细
     */
    public void record(String type, String name, String code, String action, List<Change> changes) {
        if (changes == null || changes.isEmpty()) {
            return;
        }
        var auth = SecurityContextHolder.getContext().getAuthentication();
        var attributes = RequestContextHolder.getRequestAttributes();
        var request = attributes instanceof ServletRequestAttributes servlet ? servlet.getRequest() : null;
        mapper.insert(SysAdminChange.builder()
                .resourceType(type)
                .resourceName(name)
                .resourceCode(code)
                .action(action)
                .actor(auth == null ? "system" : limit(auth.getName(), 128))
                .ip(request == null ? null : limit(request.getRemoteAddr(), 64))
                .client(request == null ? null : limit(request.getHeader("User-Agent"), 512))
                .changesJson(jsonMapper.writeValueAsString(changes))
                .createTime(LocalDateTime.now())
                .build());
    }

    /**
     * 按资源类型分页（兼容角色 / 部门旧接口）。
     *
     * @param type  资源类型
     * @param query 分页参数
     * @return 原始实体分页
     */
    public PageResponse<SysAdminChange> page(String type, PageParam query) {
        AdminChangePageQuery next = new AdminChangePageQuery();
        next.setCurrent(query.getCurrent());
        next.setSize(query.getSize());
        next.setResourceType(type);
        PageResponse<AdminChangeResponse> page = page(next);
        List<SysAdminChange> records = page.records().stream().map(this::toEntity).toList();
        return PageResponse.of(records, page.total(), query);
    }

    /**
     * 统一审计分页查询。
     *
     * @param query 分页与筛选
     * @return 分页结果
     */
    public PageResponse<AdminChangeResponse> page(AdminChangePageQuery query) {
        AdminChangePageQuery safe = query == null ? new AdminChangePageQuery() : query;
        LambdaQueryWrapper<SysAdminChange> wrapper = new LambdaQueryWrapper<>();
        if (StringUtils.hasText(safe.getResourceType())) {
            wrapper.eq(SysAdminChange::getResourceType, safe.getResourceType().trim());
        }
        if (StringUtils.hasText(safe.getResourceCode())) {
            wrapper.eq(SysAdminChange::getResourceCode, safe.getResourceCode().trim());
        }
        String keyword = StringUtils.hasText(safe.getKeyword()) ? safe.getKeyword().trim() : null;
        if (keyword != null) {
            wrapper.and(w -> w.like(SysAdminChange::getResourceName, keyword)
                    .or()
                    .like(SysAdminChange::getResourceCode, keyword)
                    .or()
                    .like(SysAdminChange::getActor, keyword)
                    .or()
                    .like(SysAdminChange::getAction, keyword));
        }
        if (safe.getFromTime() != null) {
            wrapper.ge(SysAdminChange::getCreateTime, safe.getFromTime());
        }
        if (safe.getToTime() != null) {
            wrapper.le(SysAdminChange::getCreateTime, safe.getToTime());
        }
        wrapper.orderByDesc(SysAdminChange::getCreateTime).orderByDesc(SysAdminChange::getId);
        Page<SysAdminChange> page = mapper.selectPage(
                new Page<>(safe.resolvedCurrent(), safe.resolvedSize()), wrapper);
        List<AdminChangeResponse> records = page.getRecords().stream().map(this::toResponse).toList();
        return PageResponse.of(records, page.getTotal(), safe);
    }

    private AdminChangeResponse toResponse(SysAdminChange row) {
        return new AdminChangeResponse(
                row.getId(),
                row.getResourceType(),
                row.getResourceName(),
                row.getResourceCode(),
                row.getActor(),
                row.getIp(),
                row.getClient(),
                row.getAction(),
                row.getChangesJson(),
                row.getCreateTime());
    }

    private SysAdminChange toEntity(AdminChangeResponse row) {
        return SysAdminChange.builder()
                .id(row.id())
                .resourceType(row.resourceType())
                .resourceName(row.resourceName())
                .resourceCode(row.resourceCode())
                .actor(row.actor())
                .ip(row.ip())
                .client(row.client())
                .action(row.action())
                .changesJson(row.changesJson())
                .createTime(row.createTime())
                .build();
    }

    private String limit(String value, int max) {
        return value == null || value.length() <= max ? value : value.substring(0, max);
    }
}
