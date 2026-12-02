package com.mtfm.deadman.system.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.mtfm.deadman.common.exception.BusinessException;
import com.mtfm.deadman.common.page.PageParam;
import com.mtfm.deadman.common.result.ResultCode;
import com.mtfm.deadman.common.validation.PhoneNumber;
import com.mtfm.deadman.system.domain.user.UserOperations;
import com.mtfm.deadman.system.models.request.user.CreateUserRequest;
import com.mtfm.deadman.system.models.params.user.UserAdminPageQuery;
import com.mtfm.deadman.system.entity.SysDepartment;
import com.mtfm.deadman.system.entity.UserBase;
import com.mtfm.deadman.system.util.CsvTexts;
import com.mtfm.deadman.system.models.response.org.OrgRefResponse;
import com.mtfm.deadman.system.models.response.user.UserAdminSummaryResponse;
import com.mtfm.deadman.system.models.response.user.UserImportResultResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 用户 CSV 导出与导入。导入创建启用用户，并套用与前端一致的临时强密码规则。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class UserCsvExchangeService {

    private static final int EXPORT_PAGE_LIMIT = 50;
    private static final int IMPORT_ROW_LIMIT = 1000;
    private static final int ERROR_LIMIT = 50;
    private static final String LOWER = "abcdefghijkmnopqrstuvwxyz";
    private static final String UPPER = "ABCDEFGHJKLMNPQRSTUVWXYZ";
    private static final String DIGIT = "23456789";
    private static final String SYMBOL = "!@#$%^&*";
    private static final SecureRandom RANDOM = new SecureRandom();

    private final UserAdminReadService userAdminReadService;
    private final UserAdminViewAssembler viewAssembler;
    private final UserOperations userOperations;
    private final SysDepartmentService sysDepartmentService;

    /**
     * 按当前筛选导出用户，最多 5000 条，受数据权限约束。
     *
     * @param keyword 关键词，可空
     * @param status  状态，可空
     * @return 带 UTF-8 BOM 的 CSV
     */
    public byte[] exportUsers(String keyword, Integer status) {
        StringBuilder csv = new StringBuilder();
        csv.append(CsvTexts.row(List.of("username", "name", "phone", "departmentCode", "status", "userCode")));
        csv.append('\n');
        long current = 1;
        long total = Long.MAX_VALUE;
        int written = 0;
        while (written < total && current <= EXPORT_PAGE_LIMIT) {
            UserAdminPageQuery query = new UserAdminPageQuery();
            query.setKeyword(keyword);
            query.setStatus(status);
            query.setCurrent(current);
            query.setSize(PageParam.MAX_SIZE);
            Page<UserBase> page = userAdminReadService.pageUserRecords(query);
            total = page.getTotal();
            if (page.getRecords().isEmpty()) {
                break;
            }
            for (UserAdminSummaryResponse user : viewAssembler.assembleSummaries(page.getRecords())) {
                OrgRefResponse department = user.primaryDepartment();
                csv.append(CsvTexts.row(List.of(
                        user.username(),
                        user.nickname(),
                        user.phone(),
                        department == null ? "" : department.code(),
                        user.status() == null ? "" : String.valueOf(user.status()),
                        user.userCode())));
                csv.append('\n');
                written++;
            }
            current++;
        }
        return CsvTexts.utf8Bom(csv.toString());
    }

    /**
     * 从 CSV 创建启用用户。列：username、name、phone、departmentCode（后三列可空）。
     *
     * @param file CSV 文件
     * @return 成功、失败计数、错误说明，以及本批次临时密码
     */
    public UserImportResultResponse importUsers(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "请上传 CSV 文件");
        }
        String text;
        try {
            text = new String(file.getBytes(), StandardCharsets.UTF_8);
        } catch (IOException ex) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "无法读取 CSV 文件", ex);
        }
        List<List<String>> rows = parseCsv(text);
        if (rows.isEmpty()) {
            return new UserImportResultResponse(0, 0, List.of(), null);
        }
        int dataStart = 0;
        Map<String, Integer> header = headerIndex(rows.get(0));
        if (header != null) {
            dataStart = 1;
        }
        int dataRows = rows.size() - dataStart;
        if (dataRows > IMPORT_ROW_LIMIT) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "单次最多导入 " + IMPORT_ROW_LIMIT + " 行");
        }
        String temporaryPassword = temporaryPassword();
        Map<String, Long> departmentIds = sysDepartmentService.listOrdered().stream()
                .collect(Collectors.toMap(
                        SysDepartment::getDeptCode, SysDepartment::getId, (left, right) -> left));
        int success = 0;
        int failed = 0;
        List<String> errors = new ArrayList<>();
        for (int i = dataStart; i < rows.size(); i++) {
            int lineNo = i + 1;
            try {
                importRow(rows.get(i), header, temporaryPassword, departmentIds);
                success++;
            } catch (BusinessException ex) {
                failed++;
                addError(errors, lineNo, ex.getMessage());
            } catch (RuntimeException ex) {
                failed++;
                log.warn("用户导入失败: line={}", lineNo, ex);
                addError(errors, lineNo, "导入失败");
            }
        }
        return new UserImportResultResponse(success, failed, List.copyOf(errors), success > 0 ? temporaryPassword : null);
    }

    private void importRow(
            List<String> row, Map<String, Integer> header, String temporaryPassword, Map<String, Long> departments) {
        String username = cell(row, header, "username", 0);
        String name = cell(row, header, "name", 1);
        String phone = cell(row, header, "phone", 2);
        String departmentCode = cell(row, header, "departmentcode", 3);
        if (!StringUtils.hasText(username) || username.length() < 3 || username.length() > 64) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "用户名长度须为 3-64");
        }
        if (StringUtils.hasText(name) && name.length() > 64) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "姓名最长 64 字符");
        }
        String normalizedPhone = StringUtils.hasText(phone) ? phone : null;
        if (normalizedPhone != null && !normalizedPhone.matches(PhoneNumber.PATTERN)) {
            throw new BusinessException(ResultCode.BAD_REQUEST, PhoneNumber.MESSAGE);
        }
        List<Long> departmentIds = null;
        Long primaryDepartmentId = null;
        if (StringUtils.hasText(departmentCode)) {
            Long departmentId = departments.get(departmentCode);
            if (departmentId == null) {
                throw new BusinessException(ResultCode.BAD_REQUEST, "部门编码不存在");
            }
            departmentIds = List.of(departmentId);
            primaryDepartmentId = departmentId;
        }
        userOperations.createUser(new CreateUserRequest(
                username,
                temporaryPassword,
                StringUtils.hasText(name) ? name : null,
                null,
                normalizedPhone,
                departmentIds,
                primaryDepartmentId,
                null));
    }

    private static void addError(List<String> errors, int lineNo, String message) {
        if (errors.size() >= ERROR_LIMIT) {
            return;
        }
        String text = StringUtils.hasText(message) ? message : "导入失败";
        errors.add("第 " + lineNo + " 行：" + text);
    }

    private static String cell(List<String> row, Map<String, Integer> header, String name, int fallbackIndex) {
        int index = header == null ? fallbackIndex : header.getOrDefault(name, -1);
        if (index < 0 || index >= row.size()) {
            return "";
        }
        return row.get(index).trim();
    }

    private static Map<String, Integer> headerIndex(List<String> first) {
        boolean header = false;
        for (String column : first) {
            if ("username".equalsIgnoreCase(column.trim())) {
                header = true;
                break;
            }
        }
        if (!header) {
            return null;
        }
        Map<String, Integer> index = new LinkedHashMap<>();
        for (int i = 0; i < first.size(); i++) {
            index.put(first.get(i).trim().toLowerCase(Locale.ROOT), i);
        }
        return index;
    }

    private static List<List<String>> parseCsv(String text) {
        String normalized = text.startsWith("\uFEFF") ? text.substring(1) : text;
        List<List<String>> rows = new ArrayList<>();
        List<String> row = new ArrayList<>();
        StringBuilder cell = new StringBuilder();
        boolean quoted = false;
        for (int i = 0; i < normalized.length(); i++) {
            char current = normalized.charAt(i);
            if (quoted) {
                if (current == '"') {
                    if (i + 1 < normalized.length() && normalized.charAt(i + 1) == '"') {
                        cell.append('"');
                        i++;
                    } else {
                        quoted = false;
                    }
                } else {
                    cell.append(current);
                }
                continue;
            }
            if (current == '"' && cell.isEmpty()) {
                quoted = true;
                continue;
            }
            if (current == ',') {
                row.add(cell.toString());
                cell.setLength(0);
                continue;
            }
            if (current == '\n' || current == '\r') {
                if (current == '\r' && i + 1 < normalized.length() && normalized.charAt(i + 1) == '\n') {
                    i++;
                }
                row.add(cell.toString());
                cell.setLength(0);
                pushRow(rows, row);
                row = new ArrayList<>();
                continue;
            }
            cell.append(current);
        }
        if (quoted) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "CSV 引号未闭合");
        }
        if (!cell.isEmpty() || !row.isEmpty()) {
            row.add(cell.toString());
            pushRow(rows, row);
        }
        return rows;
    }

    private static void pushRow(List<List<String>> rows, List<String> row) {
        boolean blank = row.stream().allMatch(value -> value == null || value.isBlank());
        if (!blank) {
            rows.add(row);
        }
    }

    /**
     * 生成 12 位临时密码：含大小写、数字和符号，满足密码长度 8-128。
     *
     * @return 临时密码
     */
    static String temporaryPassword() {
        String all = LOWER + UPPER + DIGIT + SYMBOL;
        char[] chars = new char[12];
        chars[0] = LOWER.charAt(RANDOM.nextInt(LOWER.length()));
        chars[1] = UPPER.charAt(RANDOM.nextInt(UPPER.length()));
        chars[2] = DIGIT.charAt(RANDOM.nextInt(DIGIT.length()));
        chars[3] = SYMBOL.charAt(RANDOM.nextInt(SYMBOL.length()));
        for (int i = 4; i < chars.length; i++) {
            chars[i] = all.charAt(RANDOM.nextInt(all.length()));
        }
        for (int i = chars.length - 1; i > 0; i--) {
            int swap = RANDOM.nextInt(i + 1);
            char hold = chars[i];
            chars[i] = chars[swap];
            chars[swap] = hold;
        }
        return new String(chars);
    }
}
