package com.mtfm.deadman.system.service;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.mtfm.deadman.system.entity.SysPermissionGroupMeta;
import com.mtfm.deadman.system.mapper.SysPermissionGroupMetaMapper;
import org.springframework.stereotype.Service;

/**
 * 权限组展示元数据的读写。
 */
@Service
public class SysPermissionGroupMetaService
        extends ServiceImpl<SysPermissionGroupMetaMapper, SysPermissionGroupMeta> {

    /**
     * 按权限组编码读取展示元数据。
     *
     * @param groupCode 权限组编码
     * @return 元数据，不存在时为 null
     */
    public SysPermissionGroupMeta findByCode(String groupCode) {
        return getById(groupCode);
    }
}
