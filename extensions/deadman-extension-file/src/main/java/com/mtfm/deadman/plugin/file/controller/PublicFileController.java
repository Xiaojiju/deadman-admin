package com.mtfm.deadman.plugin.file.controller;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;

import org.springframework.core.io.InputStreamResource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.mtfm.deadman.plugin.file.models.response.FileDownloadResource;
import com.mtfm.deadman.plugin.file.service.FileService;

import lombok.RequiredArgsConstructor;

/**
 * L1 公开文件匿名下载：按 fileCode 直链，无需登录。
 */
@RestController
@RequestMapping("/api/public/files")
@RequiredArgsConstructor
public class PublicFileController {

    private final FileService fileService;

    /**
     * 匿名下载 L1 公开文件（非 L1 或编码无效返回业务错误）。
     *
     * @param fileCode 对外文件编码
     * @return 文件流
     */
    @GetMapping("/{fileCode}")
    public ResponseEntity<InputStreamResource> download(@PathVariable String fileCode) {
        FileDownloadResource resource = fileService.openPublicDownloadByCode(fileCode);
        String encodedFilename = URLEncoder.encode(resource.getOriginalFilename(), StandardCharsets.UTF_8)
                .replace("+", "%20");
        MediaType mediaType = resource.getContentType() == null
                ? MediaType.APPLICATION_OCTET_STREAM
                : MediaType.parseMediaType(resource.getContentType());
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "inline; filename*=UTF-8''" + encodedFilename)
                .contentType(mediaType)
                .contentLength(resource.getSizeBytes() == null ? -1 : resource.getSizeBytes())
                .body(new InputStreamResource(resource.getInputStream()));
    }
}
