package com.mtfm.deadman.system.models.request.user;

import com.mtfm.deadman.common.validation.PhoneNumber;
import com.mtfm.deadman.system.models.request.org.UserPositionBindingRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.util.List;

/**
 * 管理端新增用户请求。
 *
 * @param username             用户名
 * @param password             初始密码
 * @param nickname             昵称
 * @param avatarFileId         头像文件 ID
 * @param phone                手机号
 * @param departmentIds        所属部门 ID 列表
 * @param primaryDepartmentId  主部门 ID，为空时取 departmentIds 首项
 * @param positionBindings     用户在各部门下的职位绑定
 */
public record CreateUserRequest(
        @NotBlank(message = "用户名不能为空") @Size(min = 3, max = 64, message = "用户名长度为 3-64") String username,
        @NotBlank(message = "密码不能为空") @Size(min = 8, max = 128, message = "密码长度为 8-128") String password,
        @Size(max = 64, message = "昵称最长 64 字符") String nickname,
        Long avatarFileId,
        @Pattern(regexp = PhoneNumber.PATTERN, message = PhoneNumber.MESSAGE) String phone,
        List<Long> departmentIds,
        Long primaryDepartmentId,
        List<@Valid UserPositionBindingRequest> positionBindings,
        List<Long> roleIds) {

    public CreateUserRequest(String username, String password, String nickname, Long avatarFileId,
            String phone, List<Long> departmentIds, Long primaryDepartmentId,
            List<UserPositionBindingRequest> positionBindings) {
        this(username, password, nickname, avatarFileId, phone, departmentIds, primaryDepartmentId,
                positionBindings, null);
    }
}
