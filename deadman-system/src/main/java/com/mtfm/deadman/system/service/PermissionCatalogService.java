package com.mtfm.deadman.system.service;

import com.mtfm.deadman.common.exception.BusinessException;
import com.mtfm.deadman.common.result.ResultCode;
import com.mtfm.deadman.common.permission.PermissionGroupDescriptor;
import com.mtfm.deadman.common.spi.PermissionCatalog;
import com.mtfm.deadman.system.models.request.permission.UpdatePermissionGroupMetaRequest;
import com.mtfm.deadman.system.entity.SysPermissionGroupMeta;
import com.mtfm.deadman.system.support.SystemErrorCodes;
import com.mtfm.deadman.system.support.SystemMessages;
import com.mtfm.deadman.system.models.response.permission.PermissionGroupResponse;
import com.mtfm.deadman.system.models.response.permission.PermissionItemResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

/**
 * 从运行时权限注册表提供权限目录，并合并权限组展示元数据。
 */
@Service
@RequiredArgsConstructor
public class PermissionCatalogService {

    private static final String GROUP_CODE_PATTERN = "^[A-Za-z0-9_.:-]{1,64}$";

    private final PermissionCatalog permissionCatalog;
    private final SysPermissionGroupMetaService permissionGroupMetaService;

    /**
     * 获取全部权限组，并按展示元数据覆盖名称、图标、排序和可见性。
     *
     * @return 全部权限组，按排序号、注册顺序排列
     */
    public List<PermissionGroupResponse> listAllGroups() {
        Map<String, SysPermissionGroupMeta> metas = permissionGroupMetaService.list().stream()
                .collect(Collectors.toMap(SysPermissionGroupMeta::getGroupCode, Function.identity(),
                        (left, right) -> left));
        List<PermissionGroupDescriptor> registered = permissionCatalog.listPermissionGroups();
        List<PermissionGroupResponse> groups = new ArrayList<>(registered.size());
        List<Integer> sortOrders = new ArrayList<>(registered.size());
        for (PermissionGroupDescriptor group : registered) {
            SysPermissionGroupMeta meta = metas.get(group.code());
            groups.add(toGroup(group, meta));
            sortOrders.add(meta != null && meta.getSortOrder() != null ? meta.getSortOrder() : 0);
        }
        return IntStream.range(0, groups.size())
                .boxed()
                .sorted(Comparator.comparingInt((Integer index) -> sortOrders.get(index))
                        .thenComparingInt(index -> index))
                .map(groups::get)
                .toList();
    }

    /**
     * 更新已注册权限组的展示信息，不增删权限码。
     *
     * @param groupCode 权限组编码
     * @param request   展示信息
     * @return 合并后的权限组
     */
    @Transactional(rollbackFor = Exception.class)
    public PermissionGroupResponse updateGroupMeta(String groupCode, UpdatePermissionGroupMetaRequest request) {
        String code = groupCode == null ? "" : groupCode.trim();
        if (!code.matches(GROUP_CODE_PATTERN)) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "权限组编码格式不正确");
        }
        PermissionGroupDescriptor registered = permissionCatalog.listPermissionGroups().stream()
                .filter(group -> code.equals(group.code()))
                .findFirst()
                .orElseThrow(() -> SystemMessages.of(SystemErrorCodes.PERMISSION_GROUP_NOT_FOUND));
        SysPermissionGroupMeta meta = permissionGroupMetaService.findByCode(code);
        if (meta == null) {
            meta = SysPermissionGroupMeta.builder()
                    .groupCode(code)
                    .sortOrder(0)
                    .visible(1)
                    .isDeleted(0)
                    .build();
        }
        meta.setLabel(StringUtils.hasText(request.label()) ? request.label().trim() : null);
        meta.setIcon(StringUtils.hasText(request.icon()) ? request.icon().trim() : null);
        if (request.sortOrder() != null) {
            meta.setSortOrder(request.sortOrder());
        }
        meta.setVisible(Boolean.TRUE.equals(request.visible()) ? 1 : 0);
        permissionGroupMetaService.saveOrUpdate(meta);
        return toGroup(registered, meta);
    }

    /**
     * 获取全部权限。
     *
     * @return 全部权限
     */
    public List<PermissionItemResponse> listAllPermissions() {
        return permissionCatalog.listAllPermissionItems().stream()
                .map(item -> new PermissionItemResponse(item.code(), item.label()))
                .toList();
    }

    private PermissionGroupResponse toGroup(PermissionGroupDescriptor group, SysPermissionGroupMeta meta) {
        String label = meta != null && StringUtils.hasText(meta.getLabel()) ? meta.getLabel() : group.label();
        String icon = meta != null && StringUtils.hasText(meta.getIcon()) ? meta.getIcon() : null;
        Integer sortOrder = meta != null && meta.getSortOrder() != null ? meta.getSortOrder() : 0;
        boolean visible = meta == null || meta.getVisible() == null || meta.getVisible() != 0;
        List<PermissionItemResponse> permissions = group.permissions().stream()
                .map(item -> new PermissionItemResponse(item.code(), item.label()))
                .toList();
        return new PermissionGroupResponse(group.code(), label, icon, sortOrder, visible, permissions);
    }
}
