package com.mtfm.deadman.system.util;

import java.nio.charset.StandardCharsets;
import java.util.List;

/**
 * CSV 文本转义。导出给 Excel 时带 UTF-8 BOM。
 */
public final class CsvTexts {

    private static final byte[] UTF8_BOM = new byte[] {(byte) 0xEF, (byte) 0xBB, (byte) 0xBF};

    private CsvTexts() {
    }

    /**
     * 转义一个单元格。公式开头加前缀，避免表格软件把导出内容当公式执行。
     *
     * @param value 原始文本，可为 null
     * @return CSV 单元格
     */
    public static String cell(String value) {
        String text = value == null ? "" : value;
        if (!text.isEmpty() && "=+-@".indexOf(text.charAt(0)) >= 0) {
            text = "'" + text;
        }
        boolean quote = text.indexOf(',') >= 0 || text.indexOf('"') >= 0 || text.indexOf('\n') >= 0
                || text.indexOf('\r') >= 0;
        if (!quote) {
            return text;
        }
        return '"' + text.replace("\"", "\"\"") + '"';
    }

    /**
     * 把一行单元格拼成 CSV。
     *
     * @param columns 列值
     * @return 不含换行的一行
     */
    public static String row(List<String> columns) {
        StringBuilder line = new StringBuilder();
        for (int i = 0; i < columns.size(); i++) {
            if (i > 0) {
                line.append(',');
            }
            line.append(cell(columns.get(i)));
        }
        return line.toString();
    }

    /**
     * 将 CSV 正文编码为带 BOM 的 UTF-8。
     *
     * @param csv 以换行分隔的 CSV 正文
     * @return 文件字节
     */
    public static byte[] utf8Bom(String csv) {
        byte[] body = csv.getBytes(StandardCharsets.UTF_8);
        byte[] file = new byte[UTF8_BOM.length + body.length];
        System.arraycopy(UTF8_BOM, 0, file, 0, UTF8_BOM.length);
        System.arraycopy(body, 0, file, UTF8_BOM.length, body.length);
        return file;
    }
}
