package com.mtfm.deadman.notification.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.mtfm.deadman.notification.entity.SysNotificationRecipient;
import com.mtfm.deadman.notification.models.response.NotificationInboxRow;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * 站内信收件人 Mapper。复杂分页 SQL 见 classpath:mapper/notification/SysNotificationRecipientMapper.xml。
 */
@Mapper
public interface SysNotificationRecipientMapper extends BaseMapper<SysNotificationRecipient> {

    /**
     * 分页查询收件箱（仅通知域表；发件人摘要由 Service 经 SPI 补全）。
     *
     * @param page       分页参数
     * @param userId     当前收件人
     * @param readStatus 阅读状态，可空
     * @param category   消息类别，可空
     * @param keyword    标题/正文关键字，可空
     * @return 分页结果
     */
    IPage<NotificationInboxRow> selectInboxPage(
            Page<NotificationInboxRow> page,
            @Param("userId") Long userId,
            @Param("readStatus") Integer readStatus,
            @Param("category") String category,
            @Param("keyword") String keyword);
}
