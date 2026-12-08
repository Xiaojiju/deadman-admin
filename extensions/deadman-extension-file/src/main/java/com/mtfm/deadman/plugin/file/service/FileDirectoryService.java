package com.mtfm.deadman.plugin.file.service;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import com.mtfm.deadman.common.exception.BusinessException;
import com.mtfm.deadman.common.result.ResultCode;
import com.mtfm.deadman.plugin.file.biztype.FileBizTypeRegistry;
import com.mtfm.deadman.plugin.file.entity.FileDirectory;
import com.mtfm.deadman.plugin.file.entity.FileMetadata;
import com.mtfm.deadman.plugin.file.mapper.FileDirectoryMapper;
import com.mtfm.deadman.plugin.file.mapper.FileMetadataMapper;
import com.mtfm.deadman.plugin.file.models.request.CreateFileDirectoryRequest;
import com.mtfm.deadman.plugin.file.models.request.UpdateFileDirectoryRequest;
import com.mtfm.deadman.plugin.file.models.response.FileBizTypeSizeStatResponse;
import com.mtfm.deadman.plugin.file.models.response.FileDirectoryResponse;
import com.mtfm.deadman.plugin.file.support.FileErrorCodes;
import com.mtfm.deadman.plugin.file.support.FileMessages;

import lombok.extern.slf4j.Slf4j;

/**
 * 文件目录服务：系统默认目录种子、列表统计、新建 / 更新 / 删除自定义目录。
 */
@Slf4j
@Service
public class FileDirectoryService {

    /** 系统默认目录展示名（与前端 i18n 语义对齐，顺序固定）。 */
    private static final LinkedHashMap<String, String> SYSTEM_DIR_NAMES = new LinkedHashMap<>();

    static {
        SYSTEM_DIR_NAMES.put("document", "文档库");
        SYSTEM_DIR_NAMES.put("attachment", "附件");
        SYSTEM_DIR_NAMES.put("avatar", "头像");
        SYSTEM_DIR_NAMES.put("banner", "横幅");
        SYSTEM_DIR_NAMES.put("notice", "通知");
    }

    private static final String POLICY_INHERIT = "INHERIT";
    private static final String POLICY_CUSTOM = "CUSTOM";
    private static final String DEFAULT_LEVEL = "L2";

    private final FileDirectoryMapper fileDirectoryMapper;
    private final FileMetadataMapper fileMetadataMapper;
    private final FileBizTypeRegistry fileBizTypeRegistry;
    private final FileService fileService;

    /**
     * @param fileDirectoryMapper  目录 Mapper
     * @param fileMetadataMapper   文件元数据 Mapper
     * @param fileBizTypeRegistry  业务分类注册表
     * @param fileService          文件服务（级联删除文件时复用存储清理逻辑；懒加载避免环依赖）
     */
    public FileDirectoryService(
            FileDirectoryMapper fileDirectoryMapper,
            FileMetadataMapper fileMetadataMapper,
            FileBizTypeRegistry fileBizTypeRegistry,
            @Lazy FileService fileService) {
        this.fileDirectoryMapper = fileDirectoryMapper;
        this.fileMetadataMapper = fileMetadataMapper;
        this.fileBizTypeRegistry = fileBizTypeRegistry;
        this.fileService = fileService;
    }

    /**
     * 确保系统默认目录存在，并将全部目录编码注册到 bizType 注册表。
     */
    @Transactional(rollbackFor = Exception.class)
    public void ensureSystemDirectoriesAndRegister() {
        int sort = 0;
        for (Map.Entry<String, String> entry : SYSTEM_DIR_NAMES.entrySet()) {
            String code = entry.getKey();
            FileDirectory existing = fileDirectoryMapper.selectOne(new LambdaQueryWrapper<FileDirectory>()
                    .eq(FileDirectory::getDirCode, code)
                    .last("LIMIT 1"));
            if (existing == null) {
                FileDirectory builtin = FileDirectory.builder()
                        .id(IdWorker.getId())
                        .dirCode(code)
                        .dirName(entry.getValue())
                        .parentId(null)
                        .remark("系统默认目录")
                        .systemBuiltin(1)
                        .policyMode(POLICY_CUSTOM)
                        .accessLevel(DEFAULT_LEVEL)
                        .inheritWatermark(1)
                        .sortOrder(sort++)
                        .build();
                fileDirectoryMapper.insert(builtin);
                log.info("已初始化系统文件目录：{}", code);
            }
            fileBizTypeRegistry.register(code);
        }
        List<FileDirectory> all = fileDirectoryMapper.selectList(new LambdaQueryWrapper<FileDirectory>()
                .orderByAsc(FileDirectory::getSortOrder)
                .orderByAsc(FileDirectory::getId));
        for (FileDirectory directory : all) {
            if (StringUtils.hasText(directory.getDirCode())) {
                fileBizTypeRegistry.register(directory.getDirCode());
            }
        }
    }

    /**
     * 列出全部目录（含文件数量、子目录数、占用与路径标签）。
     *
     * @return 目录列表（扁平，按排序）
     */
    public List<FileDirectoryResponse> listDirectories() {
        List<FileDirectory> directories = fileDirectoryMapper.selectList(new LambdaQueryWrapper<FileDirectory>()
                .orderByAsc(FileDirectory::getSortOrder)
                .orderByAsc(FileDirectory::getId));
        Map<String, FileBizTypeSizeStatResponse> stats = fileMetadataMapper.sumSizeGroupByBizType().stream()
                .filter(item -> StringUtils.hasText(item.bizType()))
                .collect(Collectors.toMap(
                        item -> item.bizType().trim(),
                        item -> item,
                        (a, b) -> a,
                        LinkedHashMap::new));
        Map<Long, Long> childCounts = new HashMap<>();
        for (FileDirectory directory : directories) {
            if (directory.getParentId() == null) {
                continue;
            }
            childCounts.merge(directory.getParentId(), 1L, Long::sum);
        }
        Map<Long, FileDirectory> byId = directories.stream()
                .collect(Collectors.toMap(FileDirectory::getId, d -> d, (a, b) -> a, LinkedHashMap::new));
        List<FileDirectoryResponse> result = new ArrayList<>(directories.size());
        for (FileDirectory directory : directories) {
            FileBizTypeSizeStatResponse stat = stats.get(directory.getDirCode());
            long fileCount = stat == null ? 0L : stat.count();
            long sizeBytes = stat == null ? 0L : stat.totalSizeBytes();
            long children = childCounts.getOrDefault(directory.getId(), 0L);
            result.add(toResponse(directory, byId, fileCount, children, sizeBytes));
        }
        return result;
    }

    /**
     * 新建自定义目录，并注册为可上传的 bizType。
     *
     * @param request 创建请求
     * @return 新建后的目录详情
     */
    @Transactional(rollbackFor = Exception.class)
    public FileDirectoryResponse create(CreateFileDirectoryRequest request) {
        String dirName = request.dirName().trim();
        String policyMode = request.policyMode().trim().toUpperCase();
        String accessLevel = normalizeAccessLevel(request.accessLevel());
        if (POLICY_CUSTOM.equals(policyMode) && !StringUtils.hasText(accessLevel)) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "自定义权限策略时必须选择访问层级");
        }
        if (POLICY_INHERIT.equals(policyMode)) {
            accessLevel = null;
        }
        ScopeIds scopeIds = resolveScopeIds(
                policyMode,
                accessLevel,
                request.allowedDepartmentIds(),
                request.allowedRoleIds());

        Long parentId = request.parentId();
        if (parentId != null) {
            FileDirectory parent = fileDirectoryMapper.selectById(parentId);
            if (parent == null) {
                throw FileMessages.of(FileErrorCodes.FILE_DIRECTORY_NOT_FOUND);
            }
        }

        Long duplicate = fileDirectoryMapper.selectCount(new LambdaQueryWrapper<FileDirectory>()
                .eq(FileDirectory::getDirName, dirName)
                .eq(parentId == null, FileDirectory::getParentId, null)
                .eq(parentId != null, FileDirectory::getParentId, parentId));
        if (duplicate != null && duplicate > 0) {
            throw FileMessages.of(FileErrorCodes.FILE_DIRECTORY_NAME_EXISTS);
        }

        long id = IdWorker.getId();
        String dirCode = "d" + Long.toUnsignedString(id, 36);
        int sortOrder = nextSortOrder(parentId);
        boolean inheritWatermark = request.inheritWatermark() == null || Boolean.TRUE.equals(request.inheritWatermark());

        FileDirectory directory = FileDirectory.builder()
                .id(id)
                .dirCode(dirCode)
                .dirName(dirName)
                .parentId(parentId)
                .remark(StringUtils.hasText(request.remark()) ? request.remark().trim() : null)
                .systemBuiltin(0)
                .policyMode(policyMode)
                .accessLevel(accessLevel)
                .allowedDepartmentIds(joinIds(scopeIds.departmentIds()))
                .allowedRoleIds(joinIds(scopeIds.roleIds()))
                .inheritWatermark(inheritWatermark ? 1 : 0)
                .sortOrder(sortOrder)
                .build();
        fileDirectoryMapper.insert(directory);
        fileBizTypeRegistry.register(dirCode);
        log.info("已创建文件目录：id={}, code={}, name={}, parentId={}", id, dirCode, dirName, parentId);

        Map<Long, FileDirectory> byId = loadDirectoryMap();
        byId.put(directory.getId(), directory);
        return toResponse(directory, byId, 0L, 0L, 0L);
    }

    /**
     * 更新自定义目录：名称 / 上级 / 备注 / 权限策略（系统默认目录拒绝修改）。
     *
     * @param directoryId 目录主键
     * @param request     更新请求
     * @return 更新后的目录详情
     */
    @Transactional(rollbackFor = Exception.class)
    public FileDirectoryResponse update(Long directoryId, UpdateFileDirectoryRequest request) {
        FileDirectory directory = fileDirectoryMapper.selectById(directoryId);
        if (directory == null) {
            throw FileMessages.of(FileErrorCodes.FILE_DIRECTORY_NOT_FOUND);
        }
        if (Objects.equals(directory.getSystemBuiltin(), 1)) {
            throw FileMessages.of(FileErrorCodes.FILE_DIRECTORY_SYSTEM_PROTECTED);
        }

        String dirName = request.dirName().trim();
        String policyMode = request.policyMode().trim().toUpperCase();
        String accessLevel = normalizeAccessLevel(request.accessLevel());
        if (POLICY_CUSTOM.equals(policyMode) && !StringUtils.hasText(accessLevel)) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "自定义权限策略时必须选择访问层级");
        }
        if (POLICY_INHERIT.equals(policyMode)) {
            accessLevel = null;
        }
        ScopeIds scopeIds = resolveScopeIds(
                policyMode,
                accessLevel,
                request.allowedDepartmentIds(),
                request.allowedRoleIds());

        Long parentId = request.parentId();
        if (Objects.equals(parentId, directoryId)) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "上级目录不能是自身");
        }
        Map<Long, FileDirectory> byId = loadDirectoryMap();
        if (parentId != null) {
            FileDirectory parent = byId.get(parentId);
            if (parent == null) {
                throw FileMessages.of(FileErrorCodes.FILE_DIRECTORY_NOT_FOUND);
            }
            // 禁止挂到自身子孙下，避免环
            FileDirectory cursor = parent;
            int guard = 0;
            while (cursor != null && guard++ < 64) {
                if (Objects.equals(cursor.getId(), directoryId)) {
                    throw new BusinessException(ResultCode.BAD_REQUEST, "上级目录不能是当前目录的子目录");
                }
                if (cursor.getParentId() == null) {
                    break;
                }
                cursor = byId.get(cursor.getParentId());
            }
        }

        Long duplicate = fileDirectoryMapper.selectCount(new LambdaQueryWrapper<FileDirectory>()
                .eq(FileDirectory::getDirName, dirName)
                .eq(parentId == null, FileDirectory::getParentId, null)
                .eq(parentId != null, FileDirectory::getParentId, parentId)
                .ne(FileDirectory::getId, directoryId));
        if (duplicate != null && duplicate > 0) {
            throw FileMessages.of(FileErrorCodes.FILE_DIRECTORY_NAME_EXISTS);
        }

        boolean inheritWatermark =
                request.inheritWatermark() == null || Boolean.TRUE.equals(request.inheritWatermark());
        Long previousParentId = directory.getParentId();
        directory.setDirName(dirName);
        directory.setParentId(parentId);
        directory.setRemark(StringUtils.hasText(request.remark()) ? request.remark().trim() : null);
        directory.setPolicyMode(policyMode);
        directory.setAccessLevel(accessLevel);
        directory.setAllowedDepartmentIds(joinIds(scopeIds.departmentIds()));
        directory.setAllowedRoleIds(joinIds(scopeIds.roleIds()));
        directory.setInheritWatermark(inheritWatermark ? 1 : 0);
        if (!Objects.equals(previousParentId, parentId)) {
            directory.setSortOrder(nextSortOrder(parentId));
        }
        fileDirectoryMapper.updateById(directory);
        log.info(
                "已更新文件目录：id={}, code={}, name={}, parentId={}",
                directory.getId(),
                directory.getDirCode(),
                dirName,
                parentId);

        byId.put(directory.getId(), directory);
        long fileCount = fileMetadataMapper.selectCount(new LambdaQueryWrapper<FileMetadata>()
                .eq(FileMetadata::getBizType, directory.getDirCode()));
        long childDirectoryCount = fileDirectoryMapper.selectCount(new LambdaQueryWrapper<FileDirectory>()
                .eq(FileDirectory::getParentId, directory.getId()));
        return toResponse(directory, byId, fileCount, childDirectoryCount, 0L);
    }

    /**
     * 删除自定义目录：级联删除子孙目录及目录下文件（系统默认目录拒绝删除）。
     *
     * @param directoryId 目录主键
     */
    @Transactional(rollbackFor = Exception.class)
    public void delete(Long directoryId) {
        FileDirectory root = fileDirectoryMapper.selectById(directoryId);
        if (root == null) {
            throw FileMessages.of(FileErrorCodes.FILE_DIRECTORY_NOT_FOUND);
        }
        if (Objects.equals(root.getSystemBuiltin(), 1)) {
            throw FileMessages.of(FileErrorCodes.FILE_DIRECTORY_SYSTEM_PROTECTED);
        }

        List<FileDirectory> all = fileDirectoryMapper.selectList(new LambdaQueryWrapper<>());
        Map<Long, List<FileDirectory>> childrenByParent = new HashMap<>();
        for (FileDirectory directory : all) {
            if (directory.getParentId() == null) {
                continue;
            }
            childrenByParent
                    .computeIfAbsent(directory.getParentId(), key -> new ArrayList<>())
                    .add(directory);
        }

        List<FileDirectory> subtree = new ArrayList<>();
        ArrayDeque<FileDirectory> queue = new ArrayDeque<>();
        queue.add(root);
        Set<Long> visited = new HashSet<>();
        while (!queue.isEmpty()) {
            FileDirectory current = queue.removeFirst();
            if (!visited.add(current.getId())) {
                continue;
            }
            if (Objects.equals(current.getSystemBuiltin(), 1)) {
                throw FileMessages.of(FileErrorCodes.FILE_DIRECTORY_SYSTEM_PROTECTED);
            }
            subtree.add(current);
            List<FileDirectory> children = childrenByParent.getOrDefault(current.getId(), List.of());
            queue.addAll(children);
        }

        Set<String> dirCodes = subtree.stream()
                .map(FileDirectory::getDirCode)
                .filter(StringUtils::hasText)
                .collect(Collectors.toCollection(HashSet::new));

        if (!dirCodes.isEmpty()) {
            List<FileMetadata> files = fileMetadataMapper.selectList(new LambdaQueryWrapper<FileMetadata>()
                    .in(FileMetadata::getBizType, dirCodes));
            for (FileMetadata file : files) {
                fileService.delete(file.getId());
            }
        }

        // 先删子孙再删根，顺序不影响逻辑删除，按收集顺序倒序更清晰
        for (int i = subtree.size() - 1; i >= 0; i--) {
            FileDirectory directory = subtree.get(i);
            fileDirectoryMapper.deleteById(directory.getId());
            fileBizTypeRegistry.unregister(directory.getDirCode());
        }
        log.info(
                "已删除文件目录及级联节点：rootId={}, nodes={}, bizTypes={}",
                directoryId,
                subtree.size(),
                dirCodes);
    }

    private int nextSortOrder(Long parentId) {
        List<FileDirectory> siblings = fileDirectoryMapper.selectList(new LambdaQueryWrapper<FileDirectory>()
                .eq(parentId == null, FileDirectory::getParentId, null)
                .eq(parentId != null, FileDirectory::getParentId, parentId)
                .orderByDesc(FileDirectory::getSortOrder)
                .last("LIMIT 1"));
        if (siblings.isEmpty() || siblings.get(0).getSortOrder() == null) {
            return 0;
        }
        return siblings.get(0).getSortOrder() + 1;
    }

    private Map<Long, FileDirectory> loadDirectoryMap() {
        return fileDirectoryMapper.selectList(new LambdaQueryWrapper<>()).stream()
                .collect(Collectors.toMap(FileDirectory::getId, d -> d, (a, b) -> a, HashMap::new));
    }

    private FileDirectoryResponse toResponse(
            FileDirectory directory,
            Map<Long, FileDirectory> byId,
            long fileCount,
            long childDirectoryCount,
            long totalSizeBytes) {
        String effective = resolveEffectiveLevel(directory, byId);
        return new FileDirectoryResponse(
                directory.getId(),
                directory.getDirCode(),
                directory.getDirName(),
                directory.getParentId(),
                directory.getRemark(),
                Objects.equals(directory.getSystemBuiltin(), 1),
                directory.getPolicyMode(),
                directory.getAccessLevel(),
                effective,
                parseIds(directory.getAllowedDepartmentIds()),
                parseIds(directory.getAllowedRoleIds()),
                !Objects.equals(directory.getInheritWatermark(), 0),
                directory.getSortOrder() == null ? 0 : directory.getSortOrder(),
                fileCount,
                childDirectoryCount,
                totalSizeBytes,
                buildPathLabel(directory, byId),
                directory.getCreateTime(),
                directory.getUpdateTime());
    }

    /**
     * 解析并校验目录自定义范围：CUSTOM+L3 必选部门，CUSTOM+L4 必选角色；其余清空。
     */
    private static ScopeIds resolveScopeIds(
            String policyMode, String accessLevel, List<Long> rawDepartments, List<Long> rawRoles) {
        List<Long> departmentIds = normalizeIdList(rawDepartments);
        List<Long> roleIds = normalizeIdList(rawRoles);
        if (POLICY_CUSTOM.equals(policyMode) && "L3".equals(accessLevel)) {
            if (departmentIds.isEmpty()) {
                throw new BusinessException(ResultCode.BAD_REQUEST, "L3 部门限定须至少选择一个部门");
            }
            return new ScopeIds(departmentIds, List.of());
        }
        if (POLICY_CUSTOM.equals(policyMode) && "L4".equals(accessLevel)) {
            if (roleIds.isEmpty()) {
                throw new BusinessException(ResultCode.BAD_REQUEST, "L4 敏感角色专属须至少选择一个角色");
            }
            return new ScopeIds(List.of(), roleIds);
        }
        return new ScopeIds(List.of(), List.of());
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

    /** 目录自定义访问范围（部门 / 角色）。 */
    private record ScopeIds(List<Long> departmentIds, List<Long> roleIds) {
    }

    private String resolveEffectiveLevel(FileDirectory directory, Map<Long, FileDirectory> byId) {
        FileDirectory current = directory;
        int guard = 0;
        while (current != null && guard++ < 32) {
            if (POLICY_CUSTOM.equalsIgnoreCase(current.getPolicyMode())
                    && StringUtils.hasText(current.getAccessLevel())) {
                return current.getAccessLevel().trim().toUpperCase();
            }
            if (current.getParentId() == null) {
                break;
            }
            current = byId.get(current.getParentId());
        }
        return DEFAULT_LEVEL;
    }

    private String buildPathLabel(FileDirectory directory, Map<Long, FileDirectory> byId) {
        List<String> names = new ArrayList<>();
        FileDirectory current = directory;
        int guard = 0;
        while (current != null && guard++ < 32) {
            names.add(current.getDirName());
            if (current.getParentId() == null) {
                break;
            }
            current = byId.get(current.getParentId());
        }
        names = names.reversed();
        StringBuilder builder = new StringBuilder();
        for (String name : names) {
            builder.append("/ ").append(name).append(' ');
        }
        return builder.toString().trim();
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
        return normalized;
    }
}
