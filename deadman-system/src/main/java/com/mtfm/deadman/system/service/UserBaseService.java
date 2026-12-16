package com.mtfm.deadman.system.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.mtfm.deadman.common.enums.UserStatus;
import com.mtfm.deadman.common.exception.BusinessException;
import com.mtfm.deadman.common.result.ResultCode;
import com.mtfm.deadman.core.config.properties.DeadmanProperties;
import com.mtfm.deadman.system.entity.UserBase;
import com.mtfm.deadman.system.mapper.UserBaseMapper;
import com.mtfm.deadman.system.util.UserCodeGenerator;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 用户基础信息：建档、按字段覆盖资料，以及按主键读取。不继承通用 CRUD。
 */
@Service
@RequiredArgsConstructor
public class UserBaseService {

    private final UserBaseMapper userBaseMapper;
    private final DeadmanProperties deadmanProperties;

    /**
     * 按用户 ID 读取，不存在时返回 null。
     *
     * @param userId 用户 ID
     * @return 用户基础信息，不存在时为 null
     */
    public UserBase findById(Long userId) {
        return userBaseMapper.selectById(userId);
    }

    /**
     * 按用户 ID 读取，不存在时抛出用户不存在。
     *
     * @param userId 用户 ID
     * @return 用户基础信息
     */
    public UserBase requireById(Long userId) {
        UserBase user = findById(userId);
        if (user == null) {
            throw new BusinessException(ResultCode.USER_NOT_FOUND);
        }
        return user;
    }

    /**
     * 按 ID 批量读取。空列表返回空结果。
     *
     * @param userIds 用户 ID 列表
     * @return 用户列表
     */
    public List<UserBase> listByIds(List<Long> userIds) {
        if (userIds == null || userIds.isEmpty()) {
            return List.of();
        }
        return userBaseMapper.selectByIds(userIds);
    }

    /**
     * 列出全部启用用户。
     *
     * @return 启用中的用户
     */
    public List<UserBase> listActive() {
        return userBaseMapper.selectList(new LambdaQueryWrapper<UserBase>()
                .eq(UserBase::getStatus, UserStatus.ACTIVE.getValue()));
    }

    /**
     * 统计指定 ID 列表中存在的用户数。
     *
     * @param userIds 用户 ID 列表
     * @return 存在的用户数
     */
    public long countByIds(List<Long> userIds) {
        if (userIds == null || userIds.isEmpty()) {
            return 0;
        }
        Long count = userBaseMapper.selectCount(new LambdaQueryWrapper<UserBase>().in(UserBase::getId, userIds));
        return count == null ? 0 : count;
    }

    /**
     * 管理端用户分页。关键字同时匹配昵称、用户编码，以及调用方给出的账号命中用户。
     *
     * @param current               页码，从 1 开始
     * @param size                  每页条数
     * @param status                状态，null 表示不限
     * @param keyword               关键字，空白表示不按关键字过滤
     * @param accountMatchedUserIds 登录名或手机号命中的用户 ID
     * @param departmentIds         部门 ID 列表，非空时仅返回关联到其中任一部门的用户
     * @return 用户分页
     */
    public Page<UserBase> pageForAdmin(long current, long size, Integer status, String keyword,
            List<Long> accountMatchedUserIds, List<Long> departmentIds) {
        LambdaQueryWrapper<UserBase> wrapper = new LambdaQueryWrapper<UserBase>()
                .orderByDesc(UserBase::getCreateTime);
        if (status != null) {
            wrapper.eq(UserBase::getStatus, status);
        }
        if (StringUtils.hasText(keyword)) {
            wrapper.and(w -> {
                w.like(UserBase::getNickname, keyword).or().like(UserBase::getUserCode, keyword);
                if (accountMatchedUserIds != null && !accountMatchedUserIds.isEmpty()) {
                    w.or().in(UserBase::getId, accountMatchedUserIds);
                }
            });
        }
        if (departmentIds != null && !departmentIds.isEmpty()) {
            String joined = departmentIds.stream()
                    .filter(java.util.Objects::nonNull)
                    .distinct()
                    .map(String::valueOf)
                    .reduce((a, b) -> a + "," + b)
                    .orElse("");
            if (!joined.isEmpty()) {
                wrapper.inSql(UserBase::getId,
                        "SELECT DISTINCT ud.user_id FROM sys_user_department ud WHERE ud.dept_id IN ("
                                + joined + ")");
            }
        }
        return userBaseMapper.selectPage(new Page<>(current, size), wrapper);
    }

    /**
     * 新建启用中的用户。昵称为空时用登录名代替。
     *
     * @param username     登录名，昵称缺省时使用
     * @param nickname     昵称，空白则回退为登录名
     * @param avatarFileId 头像文件 ID，可为 null
     * @return 已保存的用户
     */
    public UserBase createActive(String username, String nickname, Long avatarFileId) {
        String displayName = StringUtils.hasText(nickname) ? nickname : username;
        UserBase user = UserBase.builder()
                .userCode(UserCodeGenerator.generate(deadmanProperties.getUser().getUserCodePrefix()))
                .nickname(displayName)
                .avatarFileId(avatarFileId)
                .status(UserStatus.ACTIVE.getValue())
                .build();
        userBaseMapper.insert(user);
        return user;
    }

    /**
     * 按非空字段覆盖昵称、头像、状态。null 表示不修改。状态同步账号由调用方在返回后进行。
     *
     * @param user         已加载的用户
     * @param nickname     新昵称，null 不修改
     * @param avatarFileId 新头像，null 不修改
     * @param status       新状态，null 不修改
     * @return 用户行是否被修改
     */
    public boolean applyProfile(UserBase user, String nickname, Long avatarFileId, Integer status) {
        boolean changed = false;
        if (nickname != null) {
            user.setNickname(nickname);
            changed = true;
        }
        if (avatarFileId != null) {
            user.setAvatarFileId(avatarFileId);
            changed = true;
        }
        if (status != null) {
            user.setStatus(status);
            changed = true;
        }
        if (changed) {
            userBaseMapper.updateById(user);
        }
        return changed;
    }

    /**
     * 按用户编码读取，不存在时返回 null。
     *
     * @param userCode 用户编码
     * @return 用户，不存在时为 null
     */
    public UserBase findByUserCode(String userCode) {
        return userBaseMapper.selectOne(new LambdaQueryWrapper<UserBase>().eq(UserBase::getUserCode, userCode));
    }

    /**
     * 更新用户行。
     *
     * @param user 已修改的用户
     */
    public void update(UserBase user) {
        userBaseMapper.updateById(user);
    }

    /**
     * 记录最近一次登录时间和节点 IP。
     *
     * @param userId    用户 ID
     * @param loginTime 登录时间
     * @param loginIp   登录节点 IP，可为 null
     */
    public void recordLogin(Long userId, LocalDateTime loginTime, String loginIp) {
        userBaseMapper.update(null, new LambdaUpdateWrapper<UserBase>()
                .eq(UserBase::getId, userId)
                .set(UserBase::getLastLoginTime, loginTime)
                .set(UserBase::getLastLoginIp, loginIp));
    }

    /**
     * 逻辑删除用户行。
     *
     * @param userId 用户 ID
     */
    public void deleteById(Long userId) {
        userBaseMapper.deleteById(userId);
    }
}
