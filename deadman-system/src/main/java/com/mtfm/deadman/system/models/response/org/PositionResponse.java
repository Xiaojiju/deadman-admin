package com.mtfm.deadman.system.models.response.org;

import java.time.LocalDateTime;

/**
 * 职位详情。
 *
 * @param id             职位主键
 * @param departmentId   所属部门 ID，null 表示全局职位
 * @param departmentName 所属部门名称；全局职位时为 null
 * @param positionCode   职位编码
 * @param positionName   职位名称
 * @param sortOrder      排序号
 * @param status         状态：0-禁用，1-启用
 * @param createTime     创建时间
 * @param updateTime     更新时间
 * @param memberCount    当前关联人数
 * @param grade          职级/职级序列，例如 P3
 * @param capacity       编制人数，由管理员录入，可空
 * @param description    职责说明
 */
public record PositionResponse(
    Long id,
    Long departmentId,
    String departmentName,
    String positionCode,
    String positionName,
    Integer sortOrder,
    Integer status,
    LocalDateTime createTime,
    LocalDateTime updateTime,
    long memberCount,
    String grade,
    Integer capacity,
    String description) {
}
