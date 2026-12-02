package com.mtfm.deadman.system.service;

import com.mtfm.deadman.common.constants.CacheNames;
import com.mtfm.deadman.common.enums.AccountType;
import com.mtfm.deadman.common.enums.UserStatus;
import com.mtfm.deadman.common.exception.BusinessException;
import com.mtfm.deadman.common.result.ResultCode;
import com.mtfm.deadman.system.domain.department.DepartmentOperations;
import com.mtfm.deadman.system.domain.position.UserPositionOperations;
import com.mtfm.deadman.system.models.request.user.UpdateUserRequest;
import com.mtfm.deadman.system.entity.UserAccount;
import com.mtfm.deadman.system.entity.UserBase;
import com.mtfm.deadman.system.mapper.SysUserRoleMapper;
import com.mtfm.deadman.system.models.response.user.UserAccountBindingResponse;
import com.mtfm.deadman.system.models.response.user.UserProfileResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 用户资料查询、本人资料更新与登录记录。用户表的写入不从这里暴露。
 */
@Service
@RequiredArgsConstructor
public class UserService {

    private final UserBaseService userBaseService;
    private final UserAccountService userAccountService;
    private final DepartmentOperations departmentOperations;
    private final UserPositionOperations userPositionOperations;
    private final SysUserRoleMapper sysUserRoleMapper;
    private final UserProfileCache userProfileCache;

    /**
     * 按用户编码查询资料（带缓存）。
     *
     * @param userCode 用户编码
     * @return 用户资料
     */
    @Cacheable(value = CacheNames.USER_PROFILE, key = "#userCode")
    public UserProfileResponse getProfileByUserCode(String userCode) {
        UserBase userBase = userBaseService.findByUserCode(userCode);
        if (userBase == null) {
            throw new BusinessException(ResultCode.USER_NOT_FOUND);
        }
        return toProfileResponse(userBase);
    }

    /**
     * 失效用户资料缓存。
     *
     * @param userCode 用户编码
     */
    public void evictProfileCache(String userCode) {
        userProfileCache.evict(userCode);
    }

    /**
     * 记录后台账号本次成功登录的时间与节点 IP。空 IP 不会写成占位值。
     *
     * @param userId    用户 ID
     * @param userCode  用户编码，用于失效资料缓存
     * @param loginTime 登录时间
     * @param loginIp   登录节点 IP，无法解析时为 null
     */
    @CacheEvict(value = CacheNames.USER_PROFILE, key = "#userCode")
    public void recordLastLogin(Long userId, String userCode, LocalDateTime loginTime, String loginIp) {
        userBaseService.recordLogin(userId, loginTime, loginIp);
    }

    /**
     * 当前用户更新本人资料（昵称、头像、手机号；忽略 status、部门、职位）。
     *
     * @param userCode 用户编码
     * @param request  更新请求
     * @return 更新后的用户资料
     */
    @Transactional(rollbackFor = Exception.class)
    @CacheEvict(value = CacheNames.USER_PROFILE, key = "#userCode")
    public UserProfileResponse updateProfileByUserCode(String userCode, UpdateUserRequest request) {
        UserBase user = userBaseService.findByUserCode(userCode);
        if (user == null) {
            throw new BusinessException(ResultCode.USER_NOT_FOUND);
        }

        boolean changed = false;
        if (request.nickname() != null) {
            user.setNickname(request.nickname());
            changed = true;
        }
        if (request.avatarFileId() != null) {
            user.setAvatarFileId(request.avatarFileId());
            changed = true;
        }
        if (request.phone() != null) {
            userAccountService.bindOrUpdatePhone(user.getId(), request.phone());
            changed = true;
        }
        if (changed) {
            userBaseService.update(user);
        }
        return toProfileResponse(user);
    }

    /**
     * 校验用户存在且处于正常状态。
     *
     * @param userBase 用户实体
     */
    public void assertUserActive(UserBase userBase) {
        if (userBase == null) {
            throw new BusinessException(ResultCode.USER_NOT_FOUND);
        }
        if (userBase.getStatus() == null || userBase.getStatus() != UserStatus.ACTIVE.getValue()) {
            throw new BusinessException(ResultCode.USER_DISABLED);
        }
    }

    private UserProfileResponse toProfileResponse(UserBase userBase) {
        List<UserAccount> accountEntities = userAccountService.listByUserId(userBase.getId());

        List<UserAccountBindingResponse> accounts = accountEntities.stream().map(this::toAccountBinding).toList();
        String username = accountEntities.stream()
                .filter(a -> AccountType.USERNAME.getCode().equals(a.getAccountType()))
                .map(UserAccount::getAccountIdentifier)
                .findFirst()
                .orElse(null);
        String phone = userAccountService.findPhoneByUserId(userBase.getId());
        List<String> roleCodes = sysUserRoleMapper.selectRoleCodesByUserId(userBase.getId());

        return UserProfileResponse.builder()
                .userCode(userBase.getUserCode())
                .username(username)
                .nickname(userBase.getNickname())
                .avatarFileId(userBase.getAvatarFileId())
                .phone(phone)
                .primaryDepartment(departmentOperations.loadPrimaryDepartmentRef(userBase.getId()))
                .departments(departmentOperations.loadDepartmentRefsByUserId(userBase.getId()))
                .positionBindings(userPositionOperations.loadPositionBindingsByUserId(userBase.getId()))
                .status(userBase.getStatus())
                .accounts(accounts)
                .roleCodes(roleCodes)
                .createTime(userBase.getCreateTime())
                .lastLoginTime(userBase.getLastLoginTime())
                .lastLoginIp(userBase.getLastLoginIp())
                .build();
    }

    private UserAccountBindingResponse toAccountBinding(UserAccount account) {
        return new UserAccountBindingResponse(
                account.getAccountType(),
                account.getAccountIdentifier(),
                account.getOauthProvider(),
                account.getVerified(),
                account.getStatus());
    }
}
