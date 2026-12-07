package com.mtfm.deadman.component.process.models.response;

import java.util.List;

/**
 * 流程定义列表页顶部统计。
 *
 * @param total              定义总数（草稿 + 已发布 + 已下线）
 * @param published          已发布（运行中）数量
 * @param draft              草稿数量
 * @param deprecated         已下线数量
 * @param runningInstances   运行中实例总数
 * @param runningByDefKey    按定义键汇总的在途实例数
 */
public record ProcessDefinitionStatsResponse(
        long total,
        long published,
        long draft,
        long deprecated,
        long runningInstances,
        List<RunningByDefKey> runningByDefKey) {

    /**
     * 单个定义键的在途实例数。
     *
     * @param defKey 流程定义键
     * @param count  运行中实例数
     */
    public record RunningByDefKey(String defKey, long count) {
    }
}
