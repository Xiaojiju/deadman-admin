package com.mtfm.deadman.component.process.models.request;

import jakarta.validation.constraints.Size;

/**
 * 保存流程表单编排 Schema。
 *
 * @param formSchemaJson 表单 Schema JSON（字段 label/key/控件/系统控件）
 */
public record SaveFormSchemaRequest(@Size(max = 1_000_000) String formSchemaJson) {
}
