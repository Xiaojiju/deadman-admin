package com.mtfm.deadman.system.config;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.mtfm.deadman.common.enums.UserStatus;
import com.mtfm.deadman.system.entity.SysDictGroup;
import com.mtfm.deadman.system.entity.SysDictItem;
import com.mtfm.deadman.system.service.SysDictGroupService;
import com.mtfm.deadman.system.service.SysDictItemService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * 启动时初始化系统预设字典组与字典项（幂等）。
 */
@Slf4j
@Component
@Order(60)
@RequiredArgsConstructor
public class DictDataInitializer implements ApplicationRunner {

    private final SysDictGroupService sysDictGroupService;
    private final SysDictItemService sysDictItemService;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void run(ApplicationArguments args) {
        ensurePreset(
                "sys_user_sex",
                "用户性别",
                "人员主数据性别枚举",
                1,
                10,
                List.of(
                        item("M", "男", "1", 1),
                        item("F", "女", "2", 2),
                        item("U", "未知", "0", 3)));
        ensurePreset(
                "sys_normal_disable",
                "通用状态",
                "启用与停用通用枚举",
                1,
                20,
                List.of(
                        item("NORMAL", "正常", "1", 1),
                        item("DISABLED", "停用", "0", 2)));
        ensurePreset(
                "sys_yes_no",
                "是否",
                "是/否布尔枚举",
                1,
                30,
                List.of(
                        item("YES", "是", "1", 1),
                        item("NO", "否", "0", 2)));
        ensurePreset(
                "sys_id_type",
                "证件类型",
                "用户身份证件类型",
                1,
                40,
                List.of(
                        item("ID_CARD", "居民身份证", "ID_CARD", 1),
                        item("PASSPORT", "护照", "PASSPORT", 2),
                        item("HK_MO_PASS", "港澳通行证", "HK_MO_PASS", 3),
                        item("TW_PASS", "台湾通行证", "TW_PASS", 4),
                        item("OTHER", "其他", "OTHER", 5)));
        ensurePreset(
                "sys_notice_category",
                "通知类别",
                "站内信消息类别",
                1,
                50,
                List.of(
                        item("NOTICE", "公告", "notice", 1),
                        item("TODO", "待办", "todo", 2)));
        ensurePreset(
                "sys_notice_priority",
                "通知紧急程度",
                "站内信紧急程度",
                1,
                60,
                List.of(
                        item("NORMAL", "普通", "normal", 1),
                        item("URGENT", "紧急", "urgent", 2)));
        ensurePreset(
                "process_flow_category",
                "流程所属类别",
                "流程模型编排「流程所属类别」可选项；可在数据字典中增删改",
                1,
                70,
                List.of(
                        item("IT_PERM", "IT权限", "IT权限", 1),
                        item("IT_OPS", "IT运维权限", "IT运维权限", 2),
                        item("FINANCE", "财务审批", "财务审批", 3),
                        item("EXPENSE", "财务报销", "财务报销", 4),
                        item("PROCURE", "采购供应链", "采购供应链", 5),
                        item("HR", "人力行政", "人力行政", 6),
                        item("RELEASE", "版本发版", "版本发版", 7),
                        item("SECURITY", "安全审计", "安全审计", 8),
                        item("COMPLIANCE", "合规风控", "合规风控", 9),
                        item("COLLAB", "协同工作", "协同工作", 10)));
        log.info("系统预设字典初始化完成");
    }

    private void ensurePreset(
            String groupCode,
            String groupName,
            String remark,
            int maxLevel,
            int sortOrder,
            List<PresetItem> items) {
        SysDictGroup group = sysDictGroupService.getOne(
                new LambdaQueryWrapper<SysDictGroup>().eq(SysDictGroup::getGroupCode, groupCode));
        if (group == null) {
            group = SysDictGroup.builder()
                    .groupCode(groupCode)
                    .groupName(groupName)
                    .maxLevel(maxLevel)
                    .remark(remark)
                    .sortOrder(sortOrder)
                    .status(UserStatus.ACTIVE.getValue())
                    .systemBuiltin(1)
                    .build();
            sysDictGroupService.save(group);
            log.info("已初始化系统预设字典组: {}", groupCode);
        } else if (group.getSystemBuiltin() == null || group.getSystemBuiltin() != 1) {
            group.setSystemBuiltin(1);
            if (group.getRemark() == null || group.getRemark().isBlank()) {
                group.setRemark(remark);
            }
            sysDictGroupService.updateById(group);
            log.info("已标记系统预设字典组: {}", groupCode);
        }
        for (PresetItem preset : items) {
            ensureItem(group.getId(), preset);
        }
    }

    private void ensureItem(Long groupId, PresetItem preset) {
        long count = sysDictItemService.count(new LambdaQueryWrapper<SysDictItem>()
                .eq(SysDictItem::getGroupId, groupId)
                .eq(SysDictItem::getItemCode, preset.code()));
        if (count > 0) {
            return;
        }
        SysDictItem item = SysDictItem.builder()
                .groupId(groupId)
                .parentId(null)
                .itemCode(preset.code())
                .itemLabel(preset.label())
                .itemValue(preset.value())
                .itemLevel(1)
                .sortOrder(preset.sortOrder())
                .status(UserStatus.ACTIVE.getValue())
                .build();
        sysDictItemService.save(item);
    }

    private static PresetItem item(String code, String label, String value, int sortOrder) {
        return new PresetItem(code, label, value, sortOrder);
    }

    private record PresetItem(String code, String label, String value, int sortOrder) {
    }
}
