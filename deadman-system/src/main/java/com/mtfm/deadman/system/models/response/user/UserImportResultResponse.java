package com.mtfm.deadman.system.models.response.user;

import java.util.List;

/**
 * 用户 CSV 导入结果。
 *
 * @param success           成功创建的用户数
 * @param failed            失败行数
 * @param errors            失败说明，含文件行号，过多时截断
 * @param temporaryPassword 本批次成功用户共用的临时密码；没有成功行时为 null
 */
public record UserImportResultResponse(int success, int failed, List<String> errors, String temporaryPassword) {
}
