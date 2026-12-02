package com.mtfm.deadman.system.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.mtfm.deadman.common.page.PageParam;
import com.mtfm.deadman.common.page.PageResponse;
import com.mtfm.deadman.system.entity.SysAdminChange;
import com.mtfm.deadman.system.mapper.SysAdminChangeMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
import tools.jackson.databind.json.JsonMapper;

import java.time.LocalDateTime;
import java.util.List;

@Service
@RequiredArgsConstructor
public class AdminChangeLog {
    private final SysAdminChangeMapper mapper;
    private final JsonMapper jsonMapper;

    public record Change(String kind, String text) {
    }

    public void record(String type, String name, String code, String action, List<Change> changes) {
        if (changes.isEmpty()) return;
        var auth = SecurityContextHolder.getContext().getAuthentication();
        var attributes = RequestContextHolder.getRequestAttributes();
        var request = attributes instanceof ServletRequestAttributes servlet ? servlet.getRequest() : null;
        mapper.insert(SysAdminChange.builder()
                .resourceType(type).resourceName(name).resourceCode(code).action(action)
                .actor(auth == null ? "system" : limit(auth.getName(), 128))
                .ip(request == null ? null : limit(request.getRemoteAddr(), 64))
                .client(request == null ? null : limit(request.getHeader("User-Agent"), 512))
                .changesJson(jsonMapper.writeValueAsString(changes))
                .createTime(LocalDateTime.now()).build());
    }

    public PageResponse<SysAdminChange> page(String type, PageParam query) {
        var page = mapper.selectPage(new Page<>(query.resolvedCurrent(), query.resolvedSize()),
                new LambdaQueryWrapper<SysAdminChange>().eq(SysAdminChange::getResourceType, type)
                        .orderByDesc(SysAdminChange::getCreateTime, SysAdminChange::getId));
        return PageResponse.of(page.getRecords(), page.getTotal(), query);
    }

    private String limit(String value, int max) {
        return value == null || value.length() <= max ? value : value.substring(0, max);
    }
}
