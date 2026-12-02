package com.mtfm.deadman.notification.models.params;

import com.mtfm.deadman.common.page.PageParam;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 已发送通知分页查询。
 */
@Data
@EqualsAndHashCode(callSuper = true)
public class NotificationSentPageQuery extends PageParam {

    /** 标题关键词 */
    private String keyword;

    /** 消息类别：notice 或 todo，null 表示全部 */
    private String category;

    /** 目标类型：1-用户 2-部门 3-职位 4-全体，null 表示全部 */
    private Integer targetType;
}
