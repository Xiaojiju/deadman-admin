package com.mtfm.deadman.plugin.file.service;

import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.mtfm.deadman.common.exception.BusinessException;
import com.mtfm.deadman.common.page.PageResponse;
import com.mtfm.deadman.common.result.ResultCode;
import com.mtfm.deadman.common.spi.UserDisplayBridge;
import com.mtfm.deadman.common.spi.UserDisplaySummary;
import com.mtfm.deadman.plugin.file.biztype.FileBizTypeRegistry;
import com.mtfm.deadman.plugin.file.config.FilePluginProperties;
import com.mtfm.deadman.plugin.file.entity.FileDirectory;
import com.mtfm.deadman.plugin.file.entity.FileMetadata;
import com.mtfm.deadman.plugin.file.manager.FileStorageProviderManager;
import com.mtfm.deadman.plugin.file.mapper.FileDirectoryMapper;
import com.mtfm.deadman.plugin.file.mapper.FileMetadataMapper;
import com.mtfm.deadman.plugin.file.models.params.FilePageQuery;
import com.mtfm.deadman.plugin.file.models.request.UpdateFilePolicyRequest;
import com.mtfm.deadman.plugin.file.spi.FileStorageProvider;
import com.mtfm.deadman.plugin.file.spi.FileStorageUploadContext;
import com.mtfm.deadman.plugin.file.spi.StoredFileRef;
import com.mtfm.deadman.plugin.file.models.response.FileAccessUrlResponse;
import com.mtfm.deadman.plugin.file.models.response.FileBizTypeStatResponse;
import com.mtfm.deadman.plugin.file.models.response.FileDownloadResource;
import com.mtfm.deadman.plugin.file.models.response.FileMetadataResponse;
import com.mtfm.deadman.plugin.file.models.response.FilePublicLinkResponse;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import com.mtfm.deadman.plugin.file.support.FileErrorCodes;
import com.mtfm.deadman.plugin.file.support.FileMessages;

/**
 * 文件上传、下载与元数据管理服务。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class FileService {

    private static final String DEFAULT_ACCESS_LEVEL = "L2";
    private static final String POLICY_CUSTOM = "CUSTOM";

    private final FileMetadataMapper fileMetadataMapper;
    private final FileDirectoryMapper fileDirectoryMapper;
    private final FileStorageProviderManager providerManager;
    private final FilePluginProperties filePluginProperties;
    private final FileBizTypeRegistry fileBizTypeRegistry;
    private final UserDisplayBridge userDisplayBridge;

    /**
     * 上传文件。
     *
     * @param file              上传文件
     * @param bizType           业务分类
     * @param providerId        存储 Provider，为空时使用默认
     * @param uploaderUserId    上传人用户 ID
     * @param accessLevel       可选覆盖密级 L1–L4
     * @param watermarkEnabled  可选覆盖水印开关
     * @return 文件元数据
     */
    @Transactional(rollbackFor = Exception.class)
    public FileMetadataResponse upload(
            MultipartFile file,
            String bizType,
            String providerId,
            Long uploaderUserId,
            String accessLevel,
            Boolean watermarkEnabled) {
        if (file == null || file.isEmpty()) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "上传文件不能为空");
        }
        long maxBytes = filePluginProperties.getMaxFileSize().toBytes();
        if (file.getSize() > maxBytes) {
            throw FileMessages.of(FileErrorCodes.FILE_TOO_LARGE);
        }
        fileBizTypeRegistry.requireRegistered(bizType);
        String originalFilename = StringUtils.cleanPath(
                file.getOriginalFilename() == null ? "unknown" : file.getOriginalFilename());
        try (InputStream inputStream = file.getInputStream()) {
            return storeAndPersist(
                    inputStream,
                    originalFilename,
                    file.getContentType(),
                    file.getSize(),
                    bizType,
                    providerId,
                    uploaderUserId,
                    accessLevel,
                    watermarkEnabled);
        } catch (IOException ex) {
            throw new BusinessException(FileErrorCodes.FILE_STORAGE_ERROR, "读取上传文件失败");
        }
    }

    /**
     * 上传字节内容（服务端生成文件，如小程序码 PNG）。
     *
     * @param content          文件字节
     * @param originalFilename 原始文件名
     * @param contentType      MIME
     * @param bizType          业务分类
     * @param providerId       存储 Provider，为空时使用默认
     * @param uploaderUserId   上传人用户 ID
     * @return 文件元数据
     */
    @Transactional(rollbackFor = Exception.class)
    public FileMetadataResponse uploadBytes(
            byte[] content,
            String originalFilename,
            String contentType,
            String bizType,
            String providerId,
            Long uploaderUserId) {
        if (content == null || content.length == 0) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "上传文件不能为空");
        }
        long maxBytes = filePluginProperties.getMaxFileSize().toBytes();
        if (content.length > maxBytes) {
            throw FileMessages.of(FileErrorCodes.FILE_TOO_LARGE);
        }
        fileBizTypeRegistry.requireRegistered(bizType);
        String safeName = StringUtils.cleanPath(
            StringUtils.hasText(originalFilename) ? originalFilename : "file.bin");
        return storeAndPersist(
            new java.io.ByteArrayInputStream(content),
            safeName,
            contentType,
            content.length,
            bizType,
            providerId,
            uploaderUserId,
            null,
            null);
    }

    private FileMetadataResponse storeAndPersist(
            InputStream inputStream,
            String originalFilename,
            String contentType,
            long size,
            String bizType,
            String providerId,
            Long uploaderUserId,
            String accessLevelOverride,
            Boolean watermarkOverride) {
        FileStorageProvider provider = providerManager.require(providerId);
        StoredFileRef storedRef = provider.store(FileStorageUploadContext.builder()
                .originalFilename(originalFilename)
                .contentType(contentType)
                .size(size)
                .inputStream(inputStream)
                .bizType(bizType)
                .uploaderUserId(uploaderUserId)
                .build());
        ResolvedPolicy policy = resolveUploadPolicy(bizType, accessLevelOverride, watermarkOverride);
        FileMetadata metadata = FileMetadata.builder()
                .fileCode(generateFileCode())
                .originalFilename(originalFilename)
                .contentType(contentType)
                .sizeBytes(size)
                .providerId(storedRef.providerId())
                .storageKey(storedRef.storageKey())
                .storageBucket(storedRef.storageBucket())
                .accessUrl(storedRef.accessUrl())
                .bizType(bizType)
                .uploaderUserId(uploaderUserId)
                .accessLevel(policy.accessLevel())
                .watermarkEnabled(policy.watermarkEnabled() ? 1 : 0)
                .lockCopy(policy.lockCopy() ? 1 : 0)
                .siemAudit(policy.siemAudit() ? 1 : 0)
                .build();
        fileMetadataMapper.insert(metadata);
        return toVo(metadata);
    }

    /**
     * 更新文件访问权限与安全策略。
     *
     * @param fileId  文件主键
     * @param request 策略入参
     * @return 更新后的文件元数据
     */
    @Transactional(rollbackFor = Exception.class)
    public FileMetadataResponse updatePolicy(Long fileId, UpdateFilePolicyRequest request) {
        FileMetadata metadata = requireMetadata(fileId);
        String level = normalizeAccessLevel(request.accessLevel());
        // 文件密级不得低于所属目录有效密级
        assertLevelNotBelowDirectory(level, metadata.getBizType());
        List<Long> departmentIds = normalizeIdList(request.allowedDepartmentIds());
        List<Long> roleIds = normalizeIdList(request.allowedRoleIds());
        if ("L3".equals(level) && departmentIds.isEmpty()) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "L3 部门限定须至少选择一个部门");
        }
        if ("L4".equals(level) && roleIds.isEmpty()) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "L4 敏感角色专属须至少选择一个角色");
        }
        // 非对应密级时清空无关范围，避免脏数据
        if (!"L3".equals(level)) {
            departmentIds = List.of();
        }
        if (!"L4".equals(level)) {
            roleIds = List.of();
        }
        metadata.setAccessLevel(level);
        metadata.setWatermarkEnabled(Boolean.TRUE.equals(request.watermarkEnabled()) ? 1 : 0);
        // 禁复制 / SIEM 策略已下线，固定关闭
        metadata.setLockCopy(0);
        metadata.setSiemAudit(0);
        metadata.setAllowedDepartmentIds(joinIds(departmentIds));
        metadata.setAllowedRoleIds(joinIds(roleIds));
        fileMetadataMapper.updateById(metadata);
        log.info(
                "已更新文件策略：fileId={}, level={}, departments={}, roles={}",
                fileId,
                level,
                departmentIds.size(),
                roleIds.size());
        return toVo(requireMetadata(fileId));
    }

    /**
     * 按主键查询文件元数据（accessUrl 按存储 Provider 动态刷新）。
     *
     * @param fileId 文件主键
     * @return 文件元数据
     */
    public FileMetadataResponse getById(Long fileId) {
        return toVo(requireMetadata(fileId));
    }

    /**
     * 按文件 ID 换取当前可访问 URL（根据元数据中的 providerId 路由到对应存储插件）。
     *
     * @param fileId 文件主键
     * @return 访问地址视图
     */
    public FileAccessUrlResponse resolveAccessUrl(Long fileId) {
        FileMetadata metadata = requireMetadata(fileId);
        return new FileAccessUrlResponse(metadata.getId(), resolveFreshAccessUrl(metadata), metadata.getProviderId());
    }

    /**
     * 生成 L1 公开阅读文件的免密分享链接（非 L1 拒绝）。
     *
     * @param fileId 文件主键
     * @return 公开链接
     */
    public FilePublicLinkResponse createPublicLink(Long fileId) {
        FileMetadata metadata = requireMetadata(fileId);
        requirePublicLevel(metadata);
        return new FilePublicLinkResponse(
                metadata.getId(),
                metadata.getFileCode(),
                buildPublicShareUrl(metadata.getFileCode()));
    }

    /**
     * 按文件编码打开 L1 公开文件流（匿名下载；非 L1 或编码无效均按不存在处理）。
     *
     * @param fileCode 对外文件编码
     * @return 下载资源
     */
    public FileDownloadResource openPublicDownloadByCode(String fileCode) {
        if (!StringUtils.hasText(fileCode)) {
            throw FileMessages.of(FileErrorCodes.FILE_NOT_FOUND);
        }
        FileMetadata metadata = fileMetadataMapper.selectOne(new LambdaQueryWrapper<FileMetadata>()
                .eq(FileMetadata::getFileCode, fileCode.trim()));
        if (metadata == null) {
            throw FileMessages.of(FileErrorCodes.FILE_NOT_FOUND);
        }
        requirePublicLevel(metadata);
        FileStorageProvider provider = providerManager.require(metadata.getProviderId());
        StoredFileRef ref = toStoredRef(metadata);
        try {
            InputStream inputStream = provider.open(ref);
            return FileDownloadResource.builder()
                    .originalFilename(metadata.getOriginalFilename())
                    .contentType(metadata.getContentType())
                    .sizeBytes(metadata.getSizeBytes())
                    .inputStream(inputStream)
                    .build();
        } catch (RuntimeException ex) {
            throw new BusinessException(FileErrorCodes.FILE_STORAGE_ERROR, "打开公开文件失败");
        }
    }

    /**
     * 批量按文件 ID 换取当前可访问 URL（缺失 ID 跳过，不抛错）。
     *
     * @param fileIds 文件主键集合
     * @return fileId → 访问地址视图
     */
    public Map<Long, FileAccessUrlResponse> resolveAccessUrlsAsMap(Collection<Long> fileIds) {
        if (fileIds == null || fileIds.isEmpty()) {
            return Map.of();
        }
        List<Long> distinctIds = fileIds.stream().filter(Objects::nonNull).distinct().toList();
        if (distinctIds.isEmpty()) {
            return Map.of();
        }
        List<FileMetadata> rows = fileMetadataMapper.selectByIds(distinctIds);
        Map<Long, FileAccessUrlResponse> result = new java.util.LinkedHashMap<>();
        for (FileMetadata row : rows) {
            result.put(row.getId(),
                    new FileAccessUrlResponse(row.getId(), resolveFreshAccessUrl(row), row.getProviderId()));
        }
        return result;
    }

    /**
     * 批量按文件 ID 换取当前可访问 URL（保持入参顺序；缺失 ID 抛出 FILE_NOT_FOUND）。
     *
     * @param fileIds 文件主键集合
     * @return 访问地址列表
     */
    public List<FileAccessUrlResponse> resolveAccessUrls(Collection<Long> fileIds) {
        if (fileIds == null || fileIds.isEmpty()) {
            return List.of();
        }
        List<Long> orderedIds = new ArrayList<>();
        for (Long fileId : fileIds) {
            if (fileId != null) {
                orderedIds.add(fileId);
            }
        }
        if (orderedIds.isEmpty()) {
            return List.of();
        }
        Map<Long, FileAccessUrlResponse> found = resolveAccessUrlsAsMap(orderedIds);
        List<FileAccessUrlResponse> result = new ArrayList<>(orderedIds.size());
        for (Long fileId : orderedIds) {
            FileAccessUrlResponse url = found.get(fileId);
            if (url == null) {
                throw new BusinessException(FileErrorCodes.FILE_NOT_FOUND, "文件不存在：" + fileId);
            }
            result.add(url);
        }
        return result;
    }

    /**
     * 按主键批量查询文件元数据（保持入参顺序；缺失 ID 会抛出 FILE_NOT_FOUND）。
     *
     * @param fileIds 文件主键集合
     * @return 元数据列表
     */
    public List<FileMetadataResponse> listByIds(Collection<Long> fileIds) {
        if (fileIds == null || fileIds.isEmpty()) {
            return List.of();
        }
        List<Long> orderedIds = new ArrayList<>();
        for (Long fileId : fileIds) {
            if (fileId != null) {
                orderedIds.add(fileId);
            }
        }
        if (orderedIds.isEmpty()) {
            return List.of();
        }
        Map<Long, FileMetadataResponse> found = findByIdsAsMap(orderedIds);
        List<FileMetadataResponse> result = new ArrayList<>(orderedIds.size());
        for (Long fileId : orderedIds) {
            FileMetadataResponse meta = found.get(fileId);
            if (meta == null) {
                throw new BusinessException(FileErrorCodes.FILE_NOT_FOUND, "文件不存在：" + fileId);
            }
            result.add(meta);
        }
        return result;
    }

    /**
     * 按主键批量查询已存在的文件元数据（缺失 ID 跳过，不抛错；accessUrl 动态刷新）。
     *
     * @param fileIds 文件主键集合
     * @return fileId → 元数据
     */
    public Map<Long, FileMetadataResponse> findByIdsAsMap(Collection<Long> fileIds) {
        if (fileIds == null || fileIds.isEmpty()) {
            return Map.of();
        }
        List<Long> distinctIds = fileIds.stream().filter(Objects::nonNull).distinct().toList();
        if (distinctIds.isEmpty()) {
            return Map.of();
        }
        List<FileMetadata> rows = fileMetadataMapper.selectByIds(distinctIds);
        Map<Long, String> nicknames = loadUploaderNicknames(rows);
        return rows.stream()
                .collect(Collectors.toMap(
                        FileMetadata::getId, item -> toVo(item, nicknames), (a, b) -> a));
    }

    /**
     * 读取文件全部字节（服务端渲染/转发使用）。
     *
     * @param fileId 文件主键
     * @return 文件字节
     */
    public byte[] readBytes(Long fileId) {
        FileDownloadResource resource = openDownload(fileId);
        try (InputStream inputStream = resource.getInputStream()) {
            return inputStream.readAllBytes();
        } catch (IOException ex) {
            throw new BusinessException(FileErrorCodes.FILE_STORAGE_ERROR, "读取文件失败");
        }
    }

    /**
     * 打开文件流用于下载。
     *
     * @param fileId 文件主键
     * @return 下载资源
     */
    public FileDownloadResource openDownload(Long fileId) {
        FileMetadata metadata = requireMetadata(fileId);
        FileStorageProvider provider = providerManager.require(metadata.getProviderId());
        StoredFileRef ref = toStoredRef(metadata);
        try {
            InputStream inputStream = provider.open(ref);
            return FileDownloadResource.builder()
                    .originalFilename(metadata.getOriginalFilename())
                    .contentType(metadata.getContentType())
                    .sizeBytes(metadata.getSizeBytes())
                    .inputStream(inputStream)
                    .build();
        } catch (RuntimeException ex) {
            throw new BusinessException(FileErrorCodes.FILE_STORAGE_ERROR, "打开文件失败");
        }
    }

    /**
     * 删除文件（逻辑删除元数据并删除存储对象）。
     *
     * @param fileId 文件主键
     */
    @Transactional(rollbackFor = Exception.class)
    public void delete(Long fileId) {
        FileMetadata metadata = requireMetadata(fileId);
        FileStorageProvider provider = providerManager.require(metadata.getProviderId());
        StoredFileRef ref = toStoredRef(metadata);
        try {
            provider.delete(ref);
        } catch (RuntimeException ex) {
            log.warn("删除存储对象失败，仍继续逻辑删除元数据：fileId={}", fileId, ex);
        }
        fileMetadataMapper.deleteById(fileId);
    }

    /**
     * 分页查询文件元数据（管理端文件列表）。
     *
     * @param query 分页与筛选
     * @return 分页结果
     */
    public PageResponse<FileMetadataResponse> page(FilePageQuery query) {
        FilePageQuery safe = query == null ? new FilePageQuery() : query;
        LambdaQueryWrapper<FileMetadata> wrapper = new LambdaQueryWrapper<>();
        String keyword = StringUtils.hasText(safe.getKeyword()) ? safe.getKeyword().trim() : null;
        if (keyword != null) {
            wrapper.and(w -> w.like(FileMetadata::getOriginalFilename, keyword)
                    .or()
                    .like(FileMetadata::getFileCode, keyword));
        }
        if (StringUtils.hasText(safe.getBizType())) {
            wrapper.eq(FileMetadata::getBizType, safe.getBizType().trim());
        }
        String contentType = StringUtils.hasText(safe.getContentType()) ? safe.getContentType().trim() : null;
        if (contentType != null) {
            applyContentTypeFilter(wrapper, contentType);
        }
        wrapper.orderByDesc(FileMetadata::getCreateTime).orderByDesc(FileMetadata::getId);
        Page<FileMetadata> page = fileMetadataMapper.selectPage(
                new Page<>(safe.resolvedCurrent(), safe.resolvedSize()), wrapper);
        Map<Long, String> nicknames = loadUploaderNicknames(page.getRecords());
        List<FileMetadataResponse> records = page.getRecords().stream()
                .map(item -> toVo(item, nicknames))
                .toList();
        return PageResponse.of(records, page.getTotal(), safe);
    }

    /**
     * 按 MIME / 扩展名语义别名过滤 contentType。
     *
     * @param wrapper     查询构造器
     * @param contentType 原始过滤值
     */
    private void applyContentTypeFilter(LambdaQueryWrapper<FileMetadata> wrapper, String contentType) {
        String normalized = contentType.toLowerCase();
        if (normalized.contains("/")) {
            wrapper.likeRight(FileMetadata::getContentType, contentType);
            return;
        }
        switch (normalized) {
            case "image", "png", "jpg", "jpeg", "gif", "webp" ->
                    wrapper.likeRight(FileMetadata::getContentType, "image/");
            case "pdf" -> wrapper.and(w -> w.eq(FileMetadata::getContentType, "application/pdf")
                    .or()
                    .like(FileMetadata::getOriginalFilename, ".pdf"));
            case "docx", "doc", "word" -> wrapper.and(w -> w
                    .like(FileMetadata::getContentType, "word")
                    .or()
                    .like(FileMetadata::getOriginalFilename, ".doc"));
            case "xlsx", "xls", "excel" -> wrapper.and(w -> w
                    .like(FileMetadata::getContentType, "sheet")
                    .or()
                    .like(FileMetadata::getContentType, "excel")
                    .or()
                    .like(FileMetadata::getOriginalFilename, ".xls"));
            case "zip" -> wrapper.and(w -> w.eq(FileMetadata::getContentType, "application/zip")
                    .or()
                    .like(FileMetadata::getContentType, "compressed")
                    .or()
                    .like(FileMetadata::getOriginalFilename, ".zip"));
            default -> wrapper.like(FileMetadata::getContentType, contentType);
        }
    }

    /**
     * 列出已注册的文件业务分类。
     *
     * @return 业务分类列表
     */
    public List<String> listBizTypes() {
        return fileBizTypeRegistry.listRegistered();
    }

    /**
     * 目录树统计：合并已注册分类与库内实际出现的分类，并附带文件数量。
     *
     * @return 业务分类统计列表（按 bizType 排序）
     */
    public List<FileBizTypeStatResponse> listBizTypeStats() {
        Map<String, Long> counted = fileMetadataMapper.countGroupByBizType().stream()
                .filter(item -> StringUtils.hasText(item.bizType()))
                .collect(Collectors.toMap(
                        item -> item.bizType().trim(),
                        FileBizTypeStatResponse::count,
                        Long::sum,
                        LinkedHashMap::new));
        LinkedHashSet<String> ordered = new LinkedHashSet<>();
        ordered.addAll(fileBizTypeRegistry.listRegistered());
        ordered.addAll(counted.keySet());
        return ordered.stream()
                .filter(StringUtils::hasText)
                .map(bizType -> new FileBizTypeStatResponse(bizType, counted.getOrDefault(bizType, 0L)))
                .toList();
    }

    /**
     * 列出已注册的存储 Provider。
     *
     * @return Provider 标识列表
     */
    public List<String> listProviders() {
        return providerManager.listProviderIds();
    }

    private FileMetadata requireMetadata(Long fileId) {
        FileMetadata metadata = fileMetadataMapper.selectOne(new LambdaQueryWrapper<FileMetadata>()
                .eq(FileMetadata::getId, fileId));
        if (metadata == null) {
            throw FileMessages.of(FileErrorCodes.FILE_NOT_FOUND);
        }
        return metadata;
    }

    /** 仅 L1 允许公开链接。 */
    private static void requirePublicLevel(FileMetadata metadata) {
        String level = metadata.getAccessLevel() == null ? "" : metadata.getAccessLevel().trim().toUpperCase();
        if (!"L1".equals(level)) {
            throw FileMessages.of(FileErrorCodes.FILE_NOT_PUBLIC);
        }
    }

    /**
     * 组装匿名公开下载地址：优先 public-base-url，否则返回相对路径。
     */
    private String buildPublicShareUrl(String fileCode) {
        String path = "/api/public/files/" + fileCode;
        return absolutizeAccessUrl(path);
    }

    /**
     * 按元数据中的 provider 动态生成可访问 URL；失败时回退上传时快照。
     * 相对路径在配置了 {@code deadman.plugin.file.public-base-url} 时拼成绝对地址。
     *
     * @param metadata 文件元数据
     * @return 当前可访问 URL
     */
    private String resolveFreshAccessUrl(FileMetadata metadata) {
        String raw;
        try {
            FileStorageProvider provider = providerManager.require(metadata.getProviderId());
            raw = provider.publicAccessUrl(toStoredRef(metadata)).orElse(metadata.getAccessUrl());
        } catch (RuntimeException ex) {
            log.warn("动态刷新文件访问 URL 失败，回退快照：fileId={}, providerId={}",
                    metadata.getId(), metadata.getProviderId(), ex);
            raw = metadata.getAccessUrl();
        }
        return absolutizeAccessUrl(raw);
    }

    /**
     * 将相对 accessUrl 拼成绝对 URL（已是 http(s) 则原样返回）。
     *
     * @param accessUrl Provider 返回的访问地址
     * @return 绝对化后的地址；无法绝对化时返回原值
     */
    private String absolutizeAccessUrl(String accessUrl) {
        if (!StringUtils.hasText(accessUrl)) {
            return accessUrl;
        }
        String trimmed = accessUrl.trim();
        if (trimmed.startsWith("http://") || trimmed.startsWith("https://")) {
            return trimmed;
        }
        String base = filePluginProperties.getPublicBaseUrl();
        if (!StringUtils.hasText(base)) {
            return trimmed;
        }
        String normalizedBase = base.trim();
        while (normalizedBase.endsWith("/")) {
            normalizedBase = normalizedBase.substring(0, normalizedBase.length() - 1);
        }
        if (trimmed.startsWith("/")) {
            return normalizedBase + trimmed;
        }
        return normalizedBase + "/" + trimmed;
    }

    private static StoredFileRef toStoredRef(FileMetadata metadata) {
        return new StoredFileRef(
                metadata.getProviderId(),
                metadata.getStorageKey(),
                metadata.getAccessUrl(),
                metadata.getStorageBucket());
    }

    private FileMetadataResponse toVo(FileMetadata metadata) {
        Map<Long, String> nicknames = loadUploaderNicknames(List.of(metadata));
        return toVo(metadata, nicknames);
    }

    private FileMetadataResponse toVo(FileMetadata metadata, Map<Long, String> nicknames) {
        Long uploaderId = metadata.getUploaderUserId();
        String nickname = uploaderId == null || nicknames == null ? null : nicknames.get(uploaderId);
        return new FileMetadataResponse(
                metadata.getId(),
                metadata.getFileCode(),
                metadata.getOriginalFilename(),
                metadata.getContentType(),
                metadata.getSizeBytes(),
                metadata.getProviderId(),
                resolveFreshAccessUrl(metadata),
                metadata.getBizType(),
                uploaderId,
                nickname,
                StringUtils.hasText(metadata.getAccessLevel()) ? metadata.getAccessLevel() : DEFAULT_ACCESS_LEVEL,
                Objects.equals(metadata.getWatermarkEnabled(), 1),
                Objects.equals(metadata.getLockCopy(), 1),
                !Objects.equals(metadata.getSiemAudit(), 0),
                parseIds(metadata.getAllowedDepartmentIds()),
                parseIds(metadata.getAllowedRoleIds()),
                metadata.getCreateTime());
    }

    /**
     * 批量补全上传人展示名（昵称 → 用户编码）。
     *
     * @param rows 文件元数据
     * @return 用户 ID → 展示名
     */
    private Map<Long, String> loadUploaderNicknames(Collection<FileMetadata> rows) {
        if (rows == null || rows.isEmpty()) {
            return Collections.emptyMap();
        }
        List<Long> userIds = rows.stream()
                .map(FileMetadata::getUploaderUserId)
                .filter(Objects::nonNull)
                .distinct()
                .toList();
        if (userIds.isEmpty()) {
            return Collections.emptyMap();
        }
        Map<Long, UserDisplaySummary> summaries = userDisplayBridge.findSummariesByIds(userIds);
        if (summaries == null || summaries.isEmpty()) {
            return Collections.emptyMap();
        }
        Map<Long, String> result = new LinkedHashMap<>();
        for (Map.Entry<Long, UserDisplaySummary> entry : summaries.entrySet()) {
            UserDisplaySummary summary = entry.getValue();
            if (summary == null) {
                continue;
            }
            String label = StringUtils.hasText(summary.nickname())
                    ? summary.nickname()
                    : summary.userCode();
            if (StringUtils.hasText(label)) {
                result.put(entry.getKey(), label);
            }
        }
        return result;
    }

    private static List<Long> normalizeIdList(List<Long> raw) {
        if (raw == null || raw.isEmpty()) {
            return List.of();
        }
        return raw.stream().filter(Objects::nonNull).distinct().toList();
    }

    private static String joinIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return null;
        }
        return ids.stream().map(String::valueOf).collect(Collectors.joining(","));
    }

    private static List<Long> parseIds(String raw) {
        if (!StringUtils.hasText(raw)) {
            return List.of();
        }
        List<Long> result = new ArrayList<>();
        for (String part : raw.split(",")) {
            String trimmed = part.trim();
            if (!StringUtils.hasText(trimmed)) {
                continue;
            }
            try {
                result.add(Long.parseLong(trimmed));
            } catch (NumberFormatException ignored) {
                // 跳过脏片段
            }
        }
        return result;
    }

    /**
     * 解析上传默认策略：优先入参覆盖，其次目录有效密级与水印继承，最后 L2 默认。
     */
    private ResolvedPolicy resolveUploadPolicy(
            String bizType, String accessLevelOverride, Boolean watermarkOverride) {
        DirectoryPolicyHint hint = lookupDirectoryPolicy(bizType);
        String floor = StringUtils.hasText(hint.accessLevel()) ? hint.accessLevel() : DEFAULT_ACCESS_LEVEL;
        String level = normalizeAccessLevel(accessLevelOverride);
        if (!StringUtils.hasText(level)) {
            level = floor;
        }
        // 上传密级不得低于目录有效密级
        if (levelRank(level) < levelRank(floor)) {
            throw FileMessages.of(FileErrorCodes.FILE_LEVEL_BELOW_DIRECTORY);
        }
        boolean watermarkEnabled = watermarkOverride != null
                ? Boolean.TRUE.equals(watermarkOverride)
                : hint.watermarkEnabled();
        // 禁复制 / SIEM 策略已下线
        return new ResolvedPolicy(level, watermarkEnabled, false, false);
    }

    /**
     * 校验文件密级不低于所属目录有效密级（L1 &lt; L2 &lt; L3 &lt; L4）。
     *
     * @param fileLevel 拟设置的文件密级
     * @param bizType   文件所属目录编码
     */
    private void assertLevelNotBelowDirectory(String fileLevel, String bizType) {
        DirectoryPolicyHint hint = lookupDirectoryPolicy(bizType);
        String floor = StringUtils.hasText(hint.accessLevel()) ? hint.accessLevel() : DEFAULT_ACCESS_LEVEL;
        if (levelRank(fileLevel) < levelRank(floor)) {
            throw FileMessages.of(FileErrorCodes.FILE_LEVEL_BELOW_DIRECTORY);
        }
    }

    /** 密级序：数值越大越严格。 */
    private static int levelRank(String level) {
        if (!StringUtils.hasText(level)) {
            return 2;
        }
        return switch (level.trim().toUpperCase()) {
            case "L1" -> 1;
            case "L2" -> 2;
            case "L3" -> 3;
            case "L4" -> 4;
            default -> 2;
        };
    }

    private DirectoryPolicyHint lookupDirectoryPolicy(String bizType) {
        if (!StringUtils.hasText(bizType)) {
            return new DirectoryPolicyHint(DEFAULT_ACCESS_LEVEL, false);
        }
        FileDirectory directory = fileDirectoryMapper.selectOne(new LambdaQueryWrapper<FileDirectory>()
                .eq(FileDirectory::getDirCode, bizType.trim())
                .last("LIMIT 1"));
        if (directory == null) {
            return new DirectoryPolicyHint(DEFAULT_ACCESS_LEVEL, false);
        }
        Map<Long, FileDirectory> byId = fileDirectoryMapper.selectList(new LambdaQueryWrapper<>()).stream()
                .collect(Collectors.toMap(FileDirectory::getId, d -> d, (a, b) -> a, LinkedHashMap::new));
        String effective = resolveDirectoryEffectiveLevel(directory, byId);
        boolean watermark = !Objects.equals(directory.getInheritWatermark(), 0);
        return new DirectoryPolicyHint(effective, watermark);
    }

    private String resolveDirectoryEffectiveLevel(FileDirectory directory, Map<Long, FileDirectory> byId) {
        FileDirectory current = directory;
        int guard = 0;
        while (current != null && guard++ < 32) {
            if (POLICY_CUSTOM.equalsIgnoreCase(current.getPolicyMode())
                    && StringUtils.hasText(current.getAccessLevel())) {
                String normalized = current.getAccessLevel().trim().toUpperCase();
                return "L5".equals(normalized) ? "L4" : normalized;
            }
            if (current.getParentId() == null) {
                break;
            }
            current = byId.get(current.getParentId());
        }
        return DEFAULT_ACCESS_LEVEL;
    }

    private static String normalizeAccessLevel(String accessLevel) {
        if (!StringUtils.hasText(accessLevel)) {
            return null;
        }
        String normalized = accessLevel.trim().toUpperCase();
        // 历史 L5 数据按 L4 兼容
        if ("L5".equals(normalized)) {
            return "L4";
        }
        if (!normalized.matches("L[1-4]")) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "访问密级仅支持 L1–L4");
        }
        return normalized;
    }

    private static String generateFileCode() {
        return "F" + UUID.randomUUID().toString().replace("-", "");
    }

    /** 上传时解析出的策略快照。 */
    private record ResolvedPolicy(
            String accessLevel, boolean watermarkEnabled, boolean lockCopy, boolean siemAudit) {}

    /** 目录侧默认提示。 */
    private record DirectoryPolicyHint(String accessLevel, boolean watermarkEnabled) {}
}
