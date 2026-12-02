package com.mtfm.deadman.notification.models.params;

import com.mtfm.deadman.common.page.PageParam;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 草稿箱分页查询。
 */
@Data
@EqualsAndHashCode(callSuper = true)
public class NotificationDraftPageQuery extends PageParam {

    /** 标题关键词 */
    private String keyword;
}
