package com.mtfm.deadman.system.domain.user;

import com.mtfm.deadman.system.domain.department.DepartmentOperations;
import com.mtfm.deadman.system.domain.position.UserPositionOperations;
import com.mtfm.deadman.system.models.request.org.UserPositionBindingRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * 用户组织绑定能力：把部门和职位的写入收成一次调用，供用户维护场景组合。
 */
@Component
@RequiredArgsConstructor
public class UserOrgBindComponent {

    private final DepartmentOperations departmentOperations;
    private final UserPositionOperations userPositionOperations;

    /**
     * 新建用户时写入部门和职位。列表为空表示清空对应绑定。
     *
     * @param userId              用户 ID
     * @param departmentIds       部门 ID 列表
     * @param primaryDepartmentId 主部门 ID
     * @param positionBindings    职位绑定
     */
    public void bindForNewUser(Long userId, List<Long> departmentIds, Long primaryDepartmentId,
            List<UserPositionBindingRequest> positionBindings) {
        departmentOperations.replaceUserDepartments(userId, departmentIds, primaryDepartmentId);
        userPositionOperations.replaceUserPositionBindings(userId, positionBindings);
    }

    /**
     * 按请求覆盖部门。两个参数都为 null 时不修改。
     *
     * @param userId              用户 ID
     * @param departmentIds       部门 ID 列表，非 null 时覆盖
     * @param primaryDepartmentId 主部门 ID，仅在部门列表为 null 时单独生效
     * @return 是否修改了部门
     */
    public boolean replaceDepartments(Long userId, List<Long> departmentIds, Long primaryDepartmentId) {
        if (departmentIds != null) {
            departmentOperations.replaceUserDepartments(userId, departmentIds, primaryDepartmentId);
            return true;
        }
        if (primaryDepartmentId != null) {
            departmentOperations.replaceUserDepartments(
                    userId, departmentOperations.findDepartmentIdsByUser(userId), primaryDepartmentId);
            return true;
        }
        return false;
    }

    /**
     * 覆盖用户的职位绑定。
     *
     * @param userId           用户 ID
     * @param positionBindings 职位绑定，空列表表示清空
     */
    public void replacePositions(Long userId, List<UserPositionBindingRequest> positionBindings) {
        userPositionOperations.replaceUserPositionBindings(userId, positionBindings);
    }

    /**
     * 移除用户的全部部门和职位绑定。
     *
     * @param userId 用户 ID
     */
    public void clear(Long userId) {
        departmentOperations.removeAllDepartmentsForUser(userId);
        userPositionOperations.removeByUserId(userId);
    }
}
