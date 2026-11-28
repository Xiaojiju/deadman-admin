package com.mtfm.deadman.system.enums;

/**
 * 职位任职类型。
 */
public enum PositionDutyType {

    /** 主职 */
    PRIMARY(1),

    /** 兼任 */
    SECONDARY(2);

    private final int code;

    PositionDutyType(int code) {
        this.code = code;
    }

    public int code() {
        return code;
    }

    /**
     * 由库内编码解析；未知或空时回退主职。
     *
     * @param code 库内 SMALLINT 编码
     * @return 任职类型
     */
    public static PositionDutyType fromCode(Integer code) {
        if (code == null) {
            return PRIMARY;
        }
        for (PositionDutyType type : values()) {
            if (type.code == code) {
                return type;
            }
        }
        return PRIMARY;
    }

    /**
     * 解析请求侧枚举名；空值回退主职。
     *
     * @param value 枚举名或 null
     * @return 任职类型
     */
    public static PositionDutyType fromNullable(PositionDutyType value) {
        return value == null ? PRIMARY : value;
    }
}
