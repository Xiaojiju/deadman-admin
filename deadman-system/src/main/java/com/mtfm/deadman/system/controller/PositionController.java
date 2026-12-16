package com.mtfm.deadman.system.controller;

import com.mtfm.deadman.common.page.PageResponse;
import com.mtfm.deadman.common.result.Result;
import com.mtfm.deadman.system.models.params.audit.AdminChangePageQuery;
import com.mtfm.deadman.system.models.params.org.PositionPageQuery;
import com.mtfm.deadman.system.models.request.org.BatchPositionStatusRequest;
import com.mtfm.deadman.system.models.request.org.CreatePositionRequest;
import com.mtfm.deadman.system.models.request.org.ReplacePositionUsersRequest;
import com.mtfm.deadman.system.domain.position.UserPositionOperations;
import com.mtfm.deadman.system.models.request.org.UpdatePositionRequest;
import com.mtfm.deadman.system.service.PositionAdminService;
import com.mtfm.deadman.system.models.response.audit.AdminChangeResponse;
import com.mtfm.deadman.system.models.response.org.PositionAssignmentResponse;
import com.mtfm.deadman.system.models.response.org.PositionResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.nio.charset.StandardCharsets;
import java.util.List;

/**
 * 职位管理接口。
 */
@RestController
@RequestMapping("/api/positions")
@RequiredArgsConstructor
public class PositionController {

    private final PositionAdminService positionAdminService;
    private final UserPositionOperations userPositionOperations;

    /**
     * 职位成员列表。
     *
     * @param positionId 职位 ID
     * @return 成员任职列表
     */
    @GetMapping("/{positionId}/users")
    @PreAuthorize("hasAuthority(T(com.mtfm.deadman.system.permission.SystemPermissions.Org).POSITION_LIST_READ)")
    public Result<List<PositionAssignmentResponse>> listUsers(@PathVariable Long positionId) {
        return Result.ok(userPositionOperations.listAssignments(positionId));
    }

    /**
     * 职位变更审计列表。
     *
     * @param positionId 职位 ID
     * @param query      分页与时间筛选
     * @return 审计分页
     */
    @GetMapping("/{positionId}/audit")
    @PreAuthorize("hasAuthority(T(com.mtfm.deadman.system.permission.SystemPermissions.Org).POSITION_LIST_READ)")
    public Result<PageResponse<AdminChangeResponse>> audit(
            @PathVariable Long positionId, @Valid AdminChangePageQuery query) {
        return Result.ok(positionAdminService.pageAudit(positionId, query));
    }

    @PutMapping("/{positionId}/users")
    @PreAuthorize("hasAuthority(T(com.mtfm.deadman.system.permission.SystemPermissions.Org).POSITION_UPDATE)")
    public Result<Void> replaceUsers(@PathVariable Long positionId,
            @Valid @RequestBody ReplacePositionUsersRequest request) {
        userPositionOperations.replacePositionUsers(positionId, request);
        return Result.ok();
    }


    /**
     * 职位分页列表（含部门名称、在岗人数服务端拼接）。
     *
     * @param query 分页与筛选
     * @return 职位分页
     */
    @GetMapping("/page")
    @PreAuthorize("hasAuthority(T(com.mtfm.deadman.system.permission.SystemPermissions.Org).POSITION_LIST_READ)")
    public Result<PageResponse<PositionResponse>> page(@Valid PositionPageQuery query) {
        return Result.ok(positionAdminService.pagePositions(query));
    }

    /**
     * 职位列表
     *
     * @param departmentId 可选；传入时返回该部门职位及全局职位
     * @return 职位列表
     */
    @GetMapping
    @PreAuthorize("hasAuthority(T(com.mtfm.deadman.system.permission.SystemPermissions.Org).POSITION_LIST_READ)")
    public Result<List<PositionResponse>> list(@RequestParam(required = false) Long departmentId) {
        return Result.ok(positionAdminService.listPositions(departmentId));
    }

    /**
     * 导出职位 CSV。
     *
     * @return CSV 附件
     */
    @GetMapping(value = "/export", produces = "text/csv")
    @PreAuthorize("hasAuthority(T(com.mtfm.deadman.system.permission.SystemPermissions.Org).POSITION_LIST_READ)")
    public ResponseEntity<byte[]> export() {
        return csv("positions.csv", positionAdminService.exportPositions());
    }

    /**
     * 批量启用或停用已勾选职位。
     *
     * @param request 职位 ID 与目标状态
     * @return 空响应
     */
    @PutMapping("/batch-status")
    @PreAuthorize("hasAuthority(T(com.mtfm.deadman.system.permission.SystemPermissions.Org).POSITION_UPDATE)")
    public Result<Void> batchStatus(@Valid @RequestBody BatchPositionStatusRequest request) {
        positionAdminService.batchUpdateStatus(request);
        return Result.ok();
    }

    /**
     * 职位详情
     *
     * @param positionId 职位 ID
     * @return 职位详情
     */
    @GetMapping("/{positionId}")
    @PreAuthorize("hasAuthority(T(com.mtfm.deadman.system.permission.SystemPermissions.Org).POSITION_LIST_READ)")
    public Result<PositionResponse> detail(@PathVariable Long positionId) {
        return Result.ok(positionAdminService.getPosition(positionId));
    }

    /**
     * 创建职位
     *
     * @param request 创建职位请求
     * @return 新建职位详情
     */
    @PostMapping
    @PreAuthorize("hasAuthority(T(com.mtfm.deadman.system.permission.SystemPermissions.Org).POSITION_CREATE)")
    public Result<PositionResponse> create(@Valid @RequestBody CreatePositionRequest request) {
        return Result.ok(positionAdminService.createPosition(request));
    }

    /**
     * 更新职位
     *
     * @param positionId 职位 ID
     * @param request    更新职位请求（null 字段表示不修改）
     * @return 更新后的职位详情
     */
    @PutMapping("/{positionId}")
    @PreAuthorize("hasAuthority(T(com.mtfm.deadman.system.permission.SystemPermissions.Org).POSITION_UPDATE)")
    public Result<PositionResponse> update(@PathVariable Long positionId, @Valid @RequestBody UpdatePositionRequest request) {
        return Result.ok(positionAdminService.updatePosition(positionId, request));
    }

    /**
     * 删除职位
     *
     * @param positionId 职位 ID
     * @return 空响应
     */
    @DeleteMapping("/{positionId}")
    @PreAuthorize("hasAuthority(T(com.mtfm.deadman.system.permission.SystemPermissions.Org).POSITION_DELETE)")
    public Result<Void> delete(@PathVariable Long positionId) {
        positionAdminService.deletePosition(positionId);
        return Result.ok();
    }

    private static ResponseEntity<byte[]> csv(String filename, byte[] body) {
        ContentDisposition disposition = ContentDisposition.attachment()
                .filename(filename, StandardCharsets.UTF_8)
                .build();
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, disposition.toString())
                .contentType(new MediaType("text", "csv", StandardCharsets.UTF_8))
                .body(body);
    }
}
