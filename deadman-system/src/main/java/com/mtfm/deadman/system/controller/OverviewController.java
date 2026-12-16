package com.mtfm.deadman.system.controller;

import com.mtfm.deadman.common.result.Result;
import com.mtfm.deadman.system.models.response.overview.OverviewStatsResponse;
import com.mtfm.deadman.system.service.OverviewStatsService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 系统概览接口。
 */
@RestController
@RequestMapping("/api/overview")
@RequiredArgsConstructor
public class OverviewController {

    private final OverviewStatsService overviewStatsService;

    /**
     * 概览聚合统计（用户 / 部门 / 角色），避免前端全量拉列表再计数。
     *
     * @return 统计结果
     */
    @GetMapping("/stats")
    @PreAuthorize("isAuthenticated()")
    public Result<OverviewStatsResponse> stats() {
        return Result.ok(overviewStatsService.stats());
    }
}
