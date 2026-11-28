package com.mtfm.deadman.system.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.mtfm.deadman.common.enums.AccountType;
import com.mtfm.deadman.common.enums.UserStatus;
import com.mtfm.deadman.common.exception.BusinessException;
import com.mtfm.deadman.common.result.ResultCode;
import com.mtfm.deadman.system.entity.UserAccount;
import com.mtfm.deadman.system.mapper.UserAccountMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 用户登录账号：用户名、手机、OAuth 的查询，以及管理端建号和启停同步。
 */
@Service
@RequiredArgsConstructor
public class UserAccountService {

    private final UserAccountMapper userAccountMapper;

    /**
     * 为新用户建立用户名账号，并按需绑定手机。用户名或手机号已占用时抛出业务异常。
     *
     * @param userId   用户 ID
     * @param username 登录名
     * @param phone    手机号，空白则不绑定
     */
    public void createLoginAccount(Long userId, String username, String phone) {
        if (existsUsername(username)) {
            throw new BusinessException(ResultCode.ACCOUNT_EXISTS);
        }
        if (StringUtils.hasText(phone) && existsPhone(phone, null)) {
            throw new BusinessException(ResultCode.PHONE_EXISTS);
        }
        UserAccount account = UserAccount.builder()
                .userId(userId)
                .accountType(AccountType.USERNAME.getCode())
                .accountIdentifier(username)
                .verified(1)
                .status(UserStatus.ACTIVE.getValue())
                .build();
        userAccountMapper.insert(account);
        bindOrUpdatePhone(userId, phone);
    }

    /**
     * 把该用户全部登录账号的启停状态改成与用户状态一致。
     *
     * @param userId 用户 ID
     * @param status 目标状态
     */
    public void syncStatus(Long userId, Integer status) {
        for (UserAccount account : listByUserId(userId)) {
            account.setStatus(status);
            userAccountMapper.updateById(account);
        }
    }

    /**
     * 按用户名查询可登录账号。账号已停用时抛出业务异常。
     *
     * @param username 用户名
     * @return 用户账号，不存在时为 null
     */
    public UserAccount findByUsername(String username) {
        return findLoginable(AccountType.USERNAME.getCode(), username, null);
    }

    /**
     * 按用户名读取账号记录，不校验启停状态。供引导绑定已有账号使用。
     *
     * @param username 用户名
     * @return 用户账号，不存在时为 null
     */
    public UserAccount findUsernameRecord(String username) {
        return selectOne(AccountType.USERNAME.getCode(), username, null);
    }

    /**
     * 按手机号查询可登录账号。账号已停用时抛出业务异常。
     *
     * @param phone 手机号
     * @return 用户账号，不存在时为 null
     */
    public UserAccount findByPhone(String phone) {
        return findLoginable(AccountType.PHONE.getCode(), phone, null);
    }

    /**
     * 按 OAuth 提供商与 subject 查询可登录账号。账号已停用时抛出业务异常。
     *
     * @param provider OAuth 提供商
     * @param subject  subject
     * @return 用户账号，不存在时为 null
     */
    public UserAccount findByOAuth(String provider, String subject) {
        return findLoginable(AccountType.OAUTH.getCode(), subject, provider);
    }

    /**
     * 判断用户名是否已注册。
     *
     * @param username 用户名
     * @return 是否已注册
     */
    public boolean existsUsername(String username) {
        return count(new LambdaQueryWrapper<UserAccount>()
                .eq(UserAccount::getAccountType, AccountType.USERNAME.getCode())
                .eq(UserAccount::getAccountIdentifier, username)) > 0;
    }

    /**
     * 查询用户绑定的手机号（PHONE 类型账号标识）。
     *
     * @param userId 用户 ID
     * @return 手机号，未绑定时返回 null
     */
    public String findPhoneByUserId(Long userId) {
        UserAccount account = selectPhone(userId);
        return account == null ? null : account.getAccountIdentifier();
    }

    /**
     * 判断手机号是否已被其他用户占用。
     *
     * @param phone         手机号
     * @param excludeUserId 排除的用户 ID（更新本人手机时使用）
     * @return 是否已被占用
     */
    public boolean existsPhone(String phone, Long excludeUserId) {
        LambdaQueryWrapper<UserAccount> wrapper = new LambdaQueryWrapper<UserAccount>()
                .eq(UserAccount::getAccountType, AccountType.PHONE.getCode())
                .eq(UserAccount::getAccountIdentifier, phone);
        if (excludeUserId != null) {
            wrapper.ne(UserAccount::getUserId, excludeUserId);
        }
        return count(wrapper) > 0;
    }

    /**
     * 绑定或更新用户手机号；phone 为空时不处理。
     *
     * @param userId 用户 ID
     * @param phone  手机号
     */
    public void bindOrUpdatePhone(Long userId, String phone) {
        if (!StringUtils.hasText(phone)) {
            return;
        }
        if (existsPhone(phone, userId)) {
            throw new BusinessException(ResultCode.PHONE_EXISTS);
        }
        UserAccount existing = selectPhone(userId);
        if (existing == null) {
            userAccountMapper.insert(UserAccount.builder()
                    .userId(userId)
                    .accountType(AccountType.PHONE.getCode())
                    .accountIdentifier(phone)
                    .verified(1)
                    .status(UserStatus.ACTIVE.getValue())
                    .build());
            return;
        }
        existing.setAccountIdentifier(phone);
        existing.setVerified(1);
        userAccountMapper.updateById(existing);
    }

    /**
     * 将 OAuth 账号绑定到指定用户；若 openid 已被其他用户占用则抛出业务异常。
     *
     * @param userId   用户 ID
     * @param provider OAuth 提供商标识
     * @param subject  OAuth 用户唯一标识（如 openid）
     */
    public void bindOAuth(Long userId, String provider, String subject) {
        if (!StringUtils.hasText(provider) || !StringUtils.hasText(subject)) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "OAuth 绑定参数不完整");
        }
        UserAccount existing = findByOAuth(provider, subject);
        if (existing != null) {
            if (!existing.getUserId().equals(userId)) {
                throw new BusinessException(ResultCode.OAUTH_ALREADY_BOUND);
            }
            return;
        }
        userAccountMapper.insert(UserAccount.builder()
                .userId(userId)
                .accountType(AccountType.OAUTH.getCode())
                .accountIdentifier(subject)
                .oauthProvider(provider)
                .oauthSubject(subject)
                .verified(1)
                .status(UserStatus.ACTIVE.getValue())
                .build());
    }

    /**
     * 查询用户绑定的全部账号，按账号类型和创建时间排序。
     *
     * @param userId 用户 ID
     * @return 账号列表
     */
    public List<UserAccount> listByUserId(Long userId) {
        return userAccountMapper.selectList(new LambdaQueryWrapper<UserAccount>()
                .eq(UserAccount::getUserId, userId)
                .orderByAsc(UserAccount::getAccountType)
                .orderByAsc(UserAccount::getCreateTime));
    }

    /**
     * 删除用户全部账号记录。
     *
     * @param userId 用户 ID
     */
    public void removeByUserId(Long userId) {
        userAccountMapper.delete(new LambdaQueryWrapper<UserAccount>().eq(UserAccount::getUserId, userId));
    }

    /**
     * 批量加载用户手机号。
     *
     * @param userIds 用户 ID 列表
     * @return 用户 ID 到手机号的映射
     */
    public Map<Long, String> loadPhonesByUserIds(List<Long> userIds) {
        if (userIds == null || userIds.isEmpty()) {
            return Collections.emptyMap();
        }
        return userAccountMapper.selectList(new LambdaQueryWrapper<UserAccount>()
                        .in(UserAccount::getUserId, userIds)
                        .eq(UserAccount::getAccountType, AccountType.PHONE.getCode()))
                .stream()
                .collect(Collectors.toMap(UserAccount::getUserId, UserAccount::getAccountIdentifier, (a, b) -> a));
    }

    /**
     * 批量加载主登录用户名。
     *
     * @param userIds 用户 ID 列表
     * @return 用户 ID 到用户名的映射
     */
    public Map<Long, String> loadUsernamesByUserIds(List<Long> userIds) {
        if (userIds == null || userIds.isEmpty()) {
            return Collections.emptyMap();
        }
        return userAccountMapper.selectList(new LambdaQueryWrapper<UserAccount>()
                        .in(UserAccount::getUserId, userIds)
                        .eq(UserAccount::getAccountType, AccountType.USERNAME.getCode()))
                .stream()
                .collect(Collectors.toMap(UserAccount::getUserId, UserAccount::getAccountIdentifier, (a, b) -> a));
    }

    /**
     * 按登录名或手机号模糊匹配用户 ID。
     *
     * @param keyword 关键字
     * @return 去重后的用户 ID
     */
    public List<Long> findUserIdsByIdentifierLike(String keyword) {
        return userAccountMapper.selectList(new LambdaQueryWrapper<UserAccount>()
                        .in(UserAccount::getAccountType, AccountType.USERNAME.getCode(), AccountType.PHONE.getCode())
                        .like(UserAccount::getAccountIdentifier, keyword))
                .stream()
                .map(UserAccount::getUserId)
                .distinct()
                .toList();
    }

    private UserAccount findLoginable(String accountType, String identifier, String oauthProvider) {
        UserAccount account = selectOne(accountType, identifier, oauthProvider);
        if (account == null) {
            return null;
        }
        if (account.getStatus() != null && account.getStatus() == UserStatus.DISABLED.getValue()) {
            throw new BusinessException(ResultCode.USER_DISABLED);
        }
        return account;
    }

    private UserAccount selectPhone(Long userId) {
        return userAccountMapper.selectOne(new LambdaQueryWrapper<UserAccount>()
                .eq(UserAccount::getUserId, userId)
                .eq(UserAccount::getAccountType, AccountType.PHONE.getCode()));
    }

    private UserAccount selectOne(String accountType, String identifier, String oauthProvider) {
        LambdaQueryWrapper<UserAccount> wrapper = new LambdaQueryWrapper<UserAccount>()
                .eq(UserAccount::getAccountType, accountType)
                .eq(UserAccount::getAccountIdentifier, identifier);
        if (oauthProvider != null) {
            wrapper.eq(UserAccount::getOauthProvider, oauthProvider);
        } else {
            wrapper.isNull(UserAccount::getOauthProvider);
        }
        return userAccountMapper.selectOne(wrapper);
    }

    private long count(LambdaQueryWrapper<UserAccount> wrapper) {
        Long count = userAccountMapper.selectCount(wrapper);
        return count == null ? 0 : count;
    }
}
