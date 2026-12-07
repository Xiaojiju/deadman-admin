package com.mtfm.deadman.component.process.models.response;

/**
 * 下线前预览：只统计该定义版本上仍在运行的实例。
 *
 * @param runningInstanceCount 运行中实例数
 */
public record DeprecationPreviewResponse(long runningInstanceCount) {
}
