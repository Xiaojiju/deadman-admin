package com.mtfm.deadman.plugin.file.controller;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.List;

import org.springframework.core.io.InputStreamResource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import com.mtfm.deadman.common.page.PageResponse;
import com.mtfm.deadman.common.result.Result;
import com.mtfm.deadman.plugin.file.models.params.FilePageQuery;
import com.mtfm.deadman.plugin.file.models.request.ResolveFileUrlsRequest;
import com.mtfm.deadman.plugin.file.service.FileService;
import com.mtfm.deadman.plugin.file.models.response.FileAccessUrlResponse;
import com.mtfm.deadman.plugin.file.models.response.FileDownloadResource;
import com.mtfm.deadman.plugin.file.models.response.FileMetadataResponse;
import com.mtfm.deadman.security.LoginUser;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

/**
 * 文件上传与下载 API。
 */
@RestController
@RequestMapping("/api/files")
@RequiredArgsConstructor
public class FileController {

    private final FileService fileService;

    /**
     * 分页查询文件元数据（管理端文件库列表）。
     *
     * @param query 分页与筛选（keyword / bizType / contentType）
     * @return 分页结果
     */
    @GetMapping
    @PreAuthorize("hasAuthority(T(com.mtfm.deadman.plugin.file.permission.FilePermissions).READ)")
    public Result<PageResponse<FileMetadataResponse>> page(@Valid FilePageQuery query) {
        return Result.ok(fileService.page(query));
    }

    /**
     * 上传文件。
     *
     * @param file       上传文件
     * @param bizType    业务分类
     * @param providerId 存储 Provider，为空时使用默认
     * @param loginUser  当前登录用户
     * @return 文件元数据
     */
    @PostMapping(value = "/upload", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("hasAuthority(T(com.mtfm.deadman.plugin.file.permission.FilePermissions).UPLOAD)")
    public Result<FileMetadataResponse> upload(
            @RequestParam("file") MultipartFile file,
            @RequestParam("bizType") String bizType,
            @RequestParam(value = "providerId", required = false) String providerId,
            @AuthenticationPrincipal LoginUser loginUser) {
        Long uploaderUserId = loginUser == null ? null : loginUser.getUserId();
        return Result.ok(fileService.upload(file, bizType, providerId, uploaderUserId));
    }

    /**
     * 查询文件元数据。
     *
     * @param fileId 文件主键
     * @return 文件元数据
     */
    @GetMapping("/{fileId}")
    @PreAuthorize("hasAuthority(T(com.mtfm.deadman.plugin.file.permission.FilePermissions).READ)")
    public Result<FileMetadataResponse> getById(@PathVariable Long fileId) {
        return Result.ok(fileService.getById(fileId));
    }

    /**
     * 按文件 ID 换取当前可访问 URL（签名链每次刷新；本地相对路径可按 public-base-url 绝对化）。
     *
     * @param fileId 文件主键
     * @return 访问地址
     */
    @GetMapping("/{fileId}/url")
    @PreAuthorize("hasAuthority(T(com.mtfm.deadman.plugin.file.permission.FilePermissions).READ)")
    public Result<FileAccessUrlResponse> resolveUrl(@PathVariable Long fileId) {
        return Result.ok(fileService.resolveAccessUrl(fileId));
    }

    /**
     * 批量按文件 ID 换取当前可访问 URL。
     *
     * @param request 文件 ID 列表
     * @return 访问地址列表（与入参顺序一致）
     */
    @PostMapping("/urls")
    @PreAuthorize("hasAuthority(T(com.mtfm.deadman.plugin.file.permission.FilePermissions).READ)")
    public Result<List<FileAccessUrlResponse>> resolveUrls(@Valid @RequestBody ResolveFileUrlsRequest request) {
        return Result.ok(fileService.resolveAccessUrls(request.fileIds()));
    }

    /**
     * 下载文件。
     *
     * @param fileId 文件主键
     * @return 文件流响应
     */
    @GetMapping("/{fileId}/download")
    @PreAuthorize("hasAuthority(T(com.mtfm.deadman.plugin.file.permission.FilePermissions).DOWNLOAD)")
    public ResponseEntity<InputStreamResource> download(@PathVariable Long fileId) throws Exception {
        FileDownloadResource resource = fileService.openDownload(fileId);
        String encodedFilename = URLEncoder.encode(resource.getOriginalFilename(), StandardCharsets.UTF_8)
                .replace("+", "%20");
        MediaType mediaType = resource.getContentType() == null
                ? MediaType.APPLICATION_OCTET_STREAM
                : MediaType.parseMediaType(resource.getContentType());
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename*=UTF-8''" + encodedFilename)
                .contentType(mediaType)
                .contentLength(resource.getSizeBytes() == null ? -1 : resource.getSizeBytes())
                .body(new InputStreamResource(resource.getInputStream()));
    }

    /**
     * 删除文件。
     *
     * @param fileId 文件主键
     * @return 空响应
     */
    @DeleteMapping("/{fileId}")
    @PreAuthorize("hasAuthority(T(com.mtfm.deadman.plugin.file.permission.FilePermissions).DELETE)")
    public Result<Void> delete(@PathVariable Long fileId) {
        fileService.delete(fileId);
        return Result.ok();
    }

    /**
     * 列出已注册的文件业务分类。
     *
     * @return 业务分类列表
     */
    @GetMapping("/biz-types")
    @PreAuthorize("hasAuthority(T(com.mtfm.deadman.plugin.file.permission.FilePermissions).READ)")
    public Result<List<String>> listBizTypes() {
        return Result.ok(fileService.listBizTypes());
    }

    /**
     * 列出已注册的存储 Provider。
     *
     * @return Provider 标识列表
     */
    @GetMapping("/providers")
    @PreAuthorize("hasAuthority(T(com.mtfm.deadman.plugin.file.permission.FilePermissions).READ)")
    public Result<List<String>> listProviders() {
        return Result.ok(fileService.listProviders());
    }
}
