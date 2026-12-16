package com.mtfm.deadman.system.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.mtfm.deadman.plugin.datascope.annotation.DataScope;
import com.mtfm.deadman.system.models.params.user.UserAdminPageQuery;
import com.mtfm.deadman.system.entity.UserBase;
import com.mtfm.deadman.system.models.response.user.UserAdminDetailResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.util.List;

/**
 * 管理端用户读服务：仅负责带数据权限的查询，不做 VO 组装。
 */
@Service
@RequiredArgsConstructor
public class UserAdminReadService {

    private final UserBaseService userBaseService;
    private final UserAccountService userAccountService;
    private final UserAdminViewAssembler viewAssembler;

    /**
     * 分页查询用户基础记录（受 {@link DataScope} 约束）。
     *
     * @param query 分页与筛选条件
     * @return 用户基础信息分页
     */
    @DataScope
    public Page<UserBase> pageUserRecords(UserAdminPageQuery query) {
        List<Long> accountMatchedIds = List.of();
        String keyword = null;
        if (StringUtils.hasText(query.getKeyword())) {
            keyword = query.getKeyword().trim();
            accountMatchedIds = userAccountService.findUserIdsByIdentifierLike(keyword);
        }
        return userBaseService.pageForAdmin(
                query.resolvedCurrent(),
                query.resolvedSize(),
                query.getStatus(),
                keyword,
                accountMatchedIds,
                query.getDepartmentIds());
    }

    /**
     * 查询用户详情 VO（受 {@link DataScope} 约束）。
     *
     * @param userId 用户 ID
     * @return 用户详情
     */
    @DataScope
    public UserAdminDetailResponse getUserDetail(Long userId) {
        UserBase user = userBaseService.requireById(userId);
        return viewAssembler.toDetail(user);
    }
}
