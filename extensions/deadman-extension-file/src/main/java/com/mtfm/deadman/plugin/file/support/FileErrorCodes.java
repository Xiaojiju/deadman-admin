package com.mtfm.deadman.plugin.file.support;

/**
 * 文件模块业务码。数值与历史接口保持一致，文案键仍为 result.FILE_*。
 */
public final class FileErrorCodes {

    /** 文件不存在 */
    public static final int FILE_NOT_FOUND = 13001;

    /** 文件大小超出限制 */
    public static final int FILE_TOO_LARGE = 13002;

    /** 文件存储失败 */
    public static final int FILE_STORAGE_ERROR = 13003;

    /** 文件存储 Provider 不存在 */
    public static final int FILE_PROVIDER_NOT_FOUND = 13004;

    /** 文件业务分类未注册 */
    public static final int FILE_BIZ_TYPE_UNREGISTERED = 13005;

    /** 文件目录不存在 */
    public static final int FILE_DIRECTORY_NOT_FOUND = 13006;

    /** 同级目录名称已存在 */
    public static final int FILE_DIRECTORY_NAME_EXISTS = 13007;

    /** 系统默认目录不允许修改或删除 */
    public static final int FILE_DIRECTORY_SYSTEM_PROTECTED = 13008;

    /** 文件密级低于所属目录有效密级 */
    public static final int FILE_LEVEL_BELOW_DIRECTORY = 13009;

    /** 非 L1 公开文件，无法生成或访问公开链接 */
    public static final int FILE_NOT_PUBLIC = 13010;

    private FileErrorCodes() {}
}
