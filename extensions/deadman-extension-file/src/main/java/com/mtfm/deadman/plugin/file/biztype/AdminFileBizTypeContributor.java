package com.mtfm.deadman.plugin.file.biztype;

import java.util.List;

import org.springframework.stereotype.Component;

/**
 * 管理端常用文件业务分类：文档库、通知附件、头像、横幅等。
 */
@Component
public class AdminFileBizTypeContributor implements FileBizTypeContributor {

    /**
     * 管理端可上传的业务分类。
     *
     * @return 业务分类列表
     */
    @Override
    public List<String> contribute() {
        return List.of("document", "attachment", "avatar", "banner", "notice");
    }
}
