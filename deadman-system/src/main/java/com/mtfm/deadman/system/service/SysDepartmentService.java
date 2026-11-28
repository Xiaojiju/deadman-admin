package com.mtfm.deadman.system.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.mtfm.deadman.system.entity.SysDepartment;
import com.mtfm.deadman.system.mapper.SysDepartmentMapper;
import com.mtfm.deadman.system.support.SystemErrorCodes;
import com.mtfm.deadman.system.support.SystemMessages;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * 部门基础数据。只提供部门场景需要的读写，不暴露通用 CRUD。
 */
@Service
@RequiredArgsConstructor
public class SysDepartmentService {

    private final SysDepartmentMapper sysDepartmentMapper;

    /**
     * 按 ID 读取部门，不存在时返回 null。
     *
     * @param departmentId 部门 ID
     * @return 部门，不存在时为 null
     */
    public SysDepartment findById(Long departmentId) {
        return sysDepartmentMapper.selectById(departmentId);
    }

    /**
     * 根据 ID 获取部门，不存在时抛业务异常。
     *
     * @param departmentId 部门 ID
     * @return 部门实体
     */
    public SysDepartment requireById(Long departmentId) {
        SysDepartment department = findById(departmentId);
        if (department == null) {
            throw SystemMessages.of(SystemErrorCodes.DEPARTMENT_NOT_FOUND);
        }
        return department;
    }

    /**
     * 按 ID 批量读取。空列表返回空结果。
     *
     * @param departmentIds 部门 ID 列表
     * @return 部门列表
     */
    public List<SysDepartment> listByIds(List<Long> departmentIds) {
        if (departmentIds == null || departmentIds.isEmpty()) {
            return List.of();
        }
        return sysDepartmentMapper.selectByIds(departmentIds);
    }

    /**
     * 按排序号、部门编码列出全部部门。
     *
     * @return 部门列表
     */
    public List<SysDepartment> listOrdered() {
        return sysDepartmentMapper.selectList(new LambdaQueryWrapper<SysDepartment>()
                .orderByAsc(SysDepartment::getSortOrder)
                .orderByAsc(SysDepartment::getDeptCode));
    }

    /**
     * 按 ID 加行锁读取，不存在时再按主键确认并抛出不存在。
     *
     * @param departmentId 部门 ID
     * @return 已锁定的部门
     */
    public SysDepartment lockById(Long departmentId) {
        SysDepartment department = sysDepartmentMapper.selectOne(new LambdaQueryWrapper<SysDepartment>()
                .eq(SysDepartment::getId, departmentId)
                .last("FOR UPDATE"));
        if (department == null) {
            return requireById(departmentId);
        }
        return department;
    }

    /**
     * 部门编码是否已存在。
     *
     * @param deptCode 部门编码
     * @return 是否已存在
     */
    public boolean existsByCode(String deptCode) {
        Long count = sysDepartmentMapper.selectCount(new LambdaQueryWrapper<SysDepartment>()
                .eq(SysDepartment::getDeptCode, deptCode));
        return count != null && count > 0;
    }

    /**
     * 统计直接下级部门数量。
     *
     * @param parentId 上级部门 ID
     * @return 下级数量
     */
    public long countChildren(Long parentId) {
        Long count = sysDepartmentMapper.selectCount(new LambdaQueryWrapper<SysDepartment>()
                .eq(SysDepartment::getParentId, parentId));
        return count == null ? 0 : count;
    }

    /**
     * 插入部门。
     *
     * @param department 部门
     */
    public void insert(SysDepartment department) {
        sysDepartmentMapper.insert(department);
    }

    /**
     * 按主键更新部门。
     *
     * @param department 部门
     */
    public void update(SysDepartment department) {
        sysDepartmentMapper.updateById(department);
    }

    /**
     * 逻辑删除部门。
     *
     * @param departmentId 部门 ID
     */
    public void deleteById(Long departmentId) {
        sysDepartmentMapper.deleteById(departmentId);
    }
}
