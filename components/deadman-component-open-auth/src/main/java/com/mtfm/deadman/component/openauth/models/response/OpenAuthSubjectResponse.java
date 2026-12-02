package com.mtfm.deadman.component.openauth.models.response;

/**
 * 开放授权主体信息。
 *
 * @param realm       用户域
 * @param subjectType 主体类型
 * @param subjectId   主体主键
 * @param subjectCode 主体编码
 */
public record OpenAuthSubjectResponse(String realm, String subjectType, Long subjectId, String subjectCode) {
}
