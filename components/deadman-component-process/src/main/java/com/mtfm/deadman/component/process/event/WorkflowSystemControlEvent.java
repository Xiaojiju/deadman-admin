package com.mtfm.deadman.component.process.event;

import java.util.Map;

import lombok.Getter;
import org.springframework.context.ApplicationEvent;

/**
 * 审批通过后，按表单系统控件触发的业务事件。
 */
@Getter
public class WorkflowSystemControlEvent extends ApplicationEvent {

    /** 系统控件类型：STARTER / DEPT / BIZ_NO / BIZ_TRIGGER */
    private final String controlType;
    /** 实例 ID */
    private final Long instanceId;
    /** 业务单号 */
    private final String bizNo;
    /** 定义键 */
    private final String defKey;
    /** 定义版本 */
    private final Integer defVersion;
    /** 字段键 */
    private final String fieldKey;
    /** 触发事件码（业务触发条件） */
    private final String triggerEvent;
    /** 表单快照 */
    private final Map<String, Object> formValues;

    /**
     * @param source        事件源
     * @param controlType   控件类型
     * @param instanceId    实例 ID
     * @param bizNo         业务单号
     * @param defKey        定义键
     * @param defVersion    定义版本
     * @param fieldKey      字段键
     * @param triggerEvent  触发事件码
     * @param formValues    表单值
     */
    public WorkflowSystemControlEvent(
            Object source,
            String controlType,
            Long instanceId,
            String bizNo,
            String defKey,
            Integer defVersion,
            String fieldKey,
            String triggerEvent,
            Map<String, Object> formValues) {
        super(source);
        this.controlType = controlType;
        this.instanceId = instanceId;
        this.bizNo = bizNo;
        this.defKey = defKey;
        this.defVersion = defVersion;
        this.fieldKey = fieldKey;
        this.triggerEvent = triggerEvent;
        this.formValues = formValues == null ? Map.of() : Map.copyOf(formValues);
    }
}
