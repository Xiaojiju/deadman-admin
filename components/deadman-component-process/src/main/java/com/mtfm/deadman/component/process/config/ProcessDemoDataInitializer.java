package com.mtfm.deadman.component.process.config;

import java.util.List;

import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.mtfm.deadman.component.process.service.ProcessDefinitionService;
import com.mtfm.deadman.extension.workflow.dsl.WorkflowDsl;
import com.mtfm.deadman.extension.workflow.entity.FlowDefinition;
import com.mtfm.deadman.extension.workflow.mapper.FlowDefinitionMapper;
import com.mtfm.deadman.extension.workflow.models.request.CompleteTaskRequest;
import com.mtfm.deadman.extension.workflow.models.request.StartInstanceRequest;
import com.mtfm.deadman.extension.workflow.models.response.FlowDefinitionDetailResponse;
import com.mtfm.deadman.extension.workflow.models.response.FlowInstanceDetailResponse;
import com.mtfm.deadman.extension.workflow.models.response.FlowTaskResponse;
import com.mtfm.deadman.extension.workflow.service.WorkflowRuntimeService;
import com.mtfm.deadman.extension.workflow.support.WorkflowStatuses;
import com.mtfm.deadman.system.entity.UserBase;
import com.mtfm.deadman.system.mapper.UserBaseMapper;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * 流程中心演示数据：发布三类业务定义并发起若干真实实例，便于管理端联调。
 * <p>幂等：若已存在种子定义键 {@link #SEED_MARKER_DEF_KEY} 则整批跳过。
 */
@Slf4j
@Component
@Order(200)
@RequiredArgsConstructor
public class ProcessDemoDataInitializer implements ApplicationRunner {

    /** 种子批次标记定义键（请假流程） */
    public static final String SEED_MARKER_DEF_KEY = "hr_leave_request";

    private static final String DEF_EXPENSE = "fin_expense_claim";
    private static final String DEF_PURCHASE = "proc_purchase_apply";
    private static final String DEF_IT_DRAFT = "it_access_request";

    private final ProcessComponentProperties properties;
    private final FlowDefinitionMapper flowDefinitionMapper;
    private final ProcessDefinitionService processDefinitionService;
    private final WorkflowRuntimeService workflowRuntimeService;
    private final UserBaseMapper userBaseMapper;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void run(ApplicationArguments args) {
        if (!properties.isEnabled() || !properties.isSeedDemoData()) {
            return;
        }
        Long markerCount = flowDefinitionMapper.selectCount(new LambdaQueryWrapper<FlowDefinition>()
                .eq(FlowDefinition::getDefKey, SEED_MARKER_DEF_KEY));
        if (markerCount != null && markerCount > 0) {
            log.debug("流程演示数据已存在（defKey={}），跳过种子", SEED_MARKER_DEF_KEY);
            return;
        }

        UserBase admin = requireAdmin();
        Long adminId = admin.getId();
        Long mgrId = ensurePeer("WF_MGR_ZHANG", "张伟-部门经理");
        Long hrId = ensurePeer("WF_HR_LI", "李娜-人事专员");
        // 协作账号：出现在办理人选择器，部分节点作为非管理员办理人
        ensurePeer("WF_CFO_WANG", "王强-财务总监");
        ensurePeer("WF_LEGAL_CHEN", "陈晨-法务");
        Long financeId = ensurePeer("WF_FIN_ZHAO", "赵敏-财务专员");

        publishLeave(adminId, hrId);
        publishExpense(adminId, mgrId);
        publishPurchase(adminId, financeId);
        createItDraft(adminId);

        seedLeaveInstances(adminId, hrId);
        seedExpenseInstances(adminId, mgrId);
        seedPurchaseInstance(adminId);
        seedRejectedLeave(adminId);

        log.info(
                "流程演示数据已写入：定义 {} / {} / {} + 草稿 {}；办理人含管理员与协作账号",
                SEED_MARKER_DEF_KEY,
                DEF_EXPENSE,
                DEF_PURCHASE,
                DEF_IT_DRAFT);
    }

    private UserBase requireAdmin() {
        UserBase admin = userBaseMapper.selectOne(new LambdaQueryWrapper<UserBase>()
                .eq(UserBase::getNickname, "系统管理员")
                .last("LIMIT 1"));
        if (admin == null) {
            admin = userBaseMapper.selectOne(new LambdaQueryWrapper<UserBase>().last("LIMIT 1"));
        }
        if (admin == null) {
            throw new IllegalStateException("流程种子需要至少一个用户（请先完成超级管理员引导）");
        }
        return admin;
    }

    private Long ensurePeer(String userCode, String nickname) {
        UserBase existing = userBaseMapper.selectOne(new LambdaQueryWrapper<UserBase>()
                .eq(UserBase::getUserCode, userCode)
                .last("LIMIT 1"));
        if (existing != null) {
            return existing.getId();
        }
        UserBase byNick = userBaseMapper.selectOne(new LambdaQueryWrapper<UserBase>()
                .eq(UserBase::getNickname, nickname)
                .last("LIMIT 1"));
        if (byNick != null) {
            return byNick.getId();
        }
        UserBase peer = UserBase.builder()
                .userCode(userCode)
                .nickname(nickname)
                .status(1)
                .build();
        userBaseMapper.insert(peer);
        return peer.getId();
    }

    private void publishLeave(Long adminId, Long hrId) {
        // 主管节点挂管理员，保证登录 admin 后「待我处理」有数据；人事挂协作账号
        WorkflowDsl dsl = new WorkflowDsl(
                new WorkflowDsl.WorkflowDslMeta("员工请假申请", "人事行政", "NORMAL", SEED_MARKER_DEF_KEY, 1),
                List.of(
                        node("start", "START", "提交申请", null, null, null),
                        node("mgr", "APPROVE", "直属主管审批", "USER", String.valueOf(adminId), 24),
                        node("hr", "APPROVE", "人事备案", "USER", String.valueOf(hrId), 48),
                        node("end", "END", "销假归档", null, null, null)),
                List.of(
                        edge("start", "mgr"),
                        edge("mgr", "hr"),
                        edge("hr", "end")));
        publish(dsl);
    }

    private void publishExpense(Long adminId, Long mgrId) {
        // 高额走总监：挂管理员便于同账号走完网关；低额挂部门经理协作账号
        WorkflowDsl dsl = new WorkflowDsl(
                new WorkflowDsl.WorkflowDslMeta("费用报销审批", "财务管理", "NORMAL", DEF_EXPENSE, 1),
                List.of(
                        node("start", "START", "填写报销单", null, null, null),
                        node("intake", "APPROVE", "财务初审", "USER", String.valueOf(adminId), 24),
                        node("gw", "GATEWAY", "金额分流", null, null, null),
                        node("dept", "APPROVE", "部门经理审批", "USER", String.valueOf(mgrId), 48),
                        node("cfo", "APPROVE", "财务总监审批", "USER", String.valueOf(adminId), 72),
                        node("end", "END", "报销入账", null, null, null)),
                List.of(
                        edge("start", "intake"),
                        edge("intake", "gw"),
                        new WorkflowDsl.WorkflowDslEdge("gw", "cfo", "#form['amount'] > 1000", false),
                        new WorkflowDsl.WorkflowDslEdge("gw", "dept", null, true),
                        edge("dept", "end"),
                        edge("cfo", "end")));
        publish(dsl);
    }

    private void publishPurchase(Long adminId, Long financeId) {
        WorkflowDsl dsl = new WorkflowDsl(
                new WorkflowDsl.WorkflowDslMeta("采购申请（法务+财务并行）", "供应链", "HIGH", DEF_PURCHASE, 1),
                List.of(
                        node("start", "START", "提交采购单", null, null, null),
                        node("fork", "PARALLEL", "并行会审", null, null, null),
                        node("legal", "APPROVE", "法务合规审核", "USER", String.valueOf(adminId), 48),
                        node("finance", "APPROVE", "财务预算审核", "USER", String.valueOf(financeId), 48),
                        node("join", "JOIN", "会审汇合", null, null, null),
                        node("gm", "APPROVE", "总经理核准", "USER", String.valueOf(adminId), 72),
                        node("end", "END", "采购执行", null, null, null)),
                List.of(
                        edge("start", "fork"),
                        edge("fork", "legal"),
                        edge("fork", "finance"),
                        edge("legal", "join"),
                        edge("finance", "join"),
                        edge("join", "gm"),
                        edge("gm", "end")));
        publish(dsl);
    }

    private void createItDraft(Long adminId) {
        WorkflowDsl dsl = new WorkflowDsl(
                new WorkflowDsl.WorkflowDslMeta("信息系统账号开通", "信息技术", "NORMAL", DEF_IT_DRAFT, 1),
                List.of(
                        node("start", "START", "提交开通申请", null, null, null),
                        node("it", "APPROVE", "IT 管理员审批", "USER", String.valueOf(adminId), 24),
                        node("owner", "APPROVE", "业务负责人确认", "USER", String.valueOf(adminId), 24),
                        node("end", "END", "账号交付", null, null, null)),
                List.of(edge("start", "it"), edge("it", "owner"), edge("owner", "end")));
        processDefinitionService.createDraft(dsl);
    }

    private void publish(WorkflowDsl dsl) {
        FlowDefinitionDetailResponse draft = processDefinitionService.createDraft(dsl);
        processDefinitionService.publish(draft.id(), null);
    }

    private void seedLeaveInstances(Long adminId, Long hrId) {
        // 待办：卡在主管审批（管理员）
        start(
                SEED_MARKER_DEF_KEY,
                adminId,
                """
                {"applicant":"系统管理员","leaveType":"年假","days":3,"startDate":"2026-12-08","reason":"年底休假探亲"}
                """);

        // 已过主管，待人事；管理员侧有已办
        FlowInstanceDetailResponse mid = start(
                SEED_MARKER_DEF_KEY,
                adminId,
                """
                {"applicant":"系统管理员","leaveType":"事假","days":1,"startDate":"2026-12-05","reason":"办理子女入学手续"}
                """);
        approvePending(mid, adminId, "同意，注意做好工作交接。");

        // 全流程办结 → 触发归档
        FlowInstanceDetailResponse done = start(
                SEED_MARKER_DEF_KEY,
                adminId,
                """
                {"applicant":"系统管理员","leaveType":"病假","days":2,"startDate":"2026-11-20","reason":"急性肠胃炎就医，附医院证明"}
                """);
        FlowInstanceDetailResponse afterMgr = approvePending(done, adminId, "已核实病假材料，同意。");
        approvePendingForUser(afterMgr, hrId, "人事已备案，假期计入考勤。");
    }

    private void seedExpenseInstances(Long adminId, Long mgrId) {
        // 待初审（管理员）
        start(
                DEF_EXPENSE,
                adminId,
                """
                {"title":"华东客户拜访差旅","amount":2860.5,"currency":"CNY","costCenter":"销售一部","invoiceCount":4}
                """);

        // 高额：初审通过 → 财务总监（cfo）；管理员已办
        FlowInstanceDetailResponse high = start(
                DEF_EXPENSE,
                adminId,
                """
                {"title":"Q4 渠道峰会赞助","amount":18000,"currency":"CNY","costCenter":"市场中心","invoiceCount":2}
                """);
        approvePending(high, adminId, "票据齐全，金额超阈值转总监。");

        // 低额：初审通过 → 部门经理
        FlowInstanceDetailResponse low = start(
                DEF_EXPENSE,
                adminId,
                """
                {"title":"办公耗材采购","amount":680,"currency":"CNY","costCenter":"行政部","invoiceCount":1}
                """);
        FlowInstanceDetailResponse afterIntake = approvePending(low, adminId, "小额报销，转部门经理。");
        if (afterIntake != null && StringUtils.hasText(String.valueOf(mgrId))) {
            // 停留在部门经理待办，供协作账号演示
            log.debug("低额报销已至部门经理 userId={}", mgrId);
        }
    }

    private void seedPurchaseInstance(Long adminId) {
        start(
                DEF_PURCHASE,
                adminId,
                """
                {"item":"服务器机柜 PDU","qty":6,"budget":42000,"vendor":"施耐德电气","needBy":"2027-01-15"}
                """);
    }

    private void seedRejectedLeave(Long adminId) {
        FlowInstanceDetailResponse inst = start(
                SEED_MARKER_DEF_KEY,
                adminId,
                """
                {"applicant":"系统管理员","leaveType":"年假","days":10,"startDate":"2026-12-20","reason":"连续长假，项目关键窗口冲突"}
                """);
        FlowTaskResponse pending = findPending(inst, adminId);
        if (pending == null) {
            return;
        }
        workflowRuntimeService.completeTask(
                pending.id(),
                new CompleteTaskRequest("REJECTED", "项目上线窗口冲突，请改期后再提。"),
                adminId);
    }

    private FlowInstanceDetailResponse start(String defKey, Long starterUserId, String formJson) {
        return workflowRuntimeService.start(new StartInstanceRequest(defKey, formJson.trim()), starterUserId);
    }

    private FlowInstanceDetailResponse approvePending(
            FlowInstanceDetailResponse detail, Long operatorId, String comment) {
        FlowTaskResponse pending = findPending(detail, operatorId);
        if (pending == null) {
            log.warn("种子办理跳过：实例 {} 无操作人 {} 的待办", detail == null ? null : detail.bizNo(), operatorId);
            return detail;
        }
        return workflowRuntimeService.completeTask(
                pending.id(), new CompleteTaskRequest("APPROVED", comment), operatorId);
    }

    private FlowInstanceDetailResponse approvePendingForUser(
            FlowInstanceDetailResponse detail, Long operatorId, String comment) {
        FlowTaskResponse pending = findPendingAny(detail);
        if (pending == null || !operatorId.equals(pending.assigneeUserId())) {
            // 按办理人再扫一遍时间轴
            pending = findPending(detail, operatorId);
        }
        if (pending == null) {
            log.warn("种子人事办理跳过：实例 {} 无 userId={} 待办", detail.bizNo(), operatorId);
            return detail;
        }
        return workflowRuntimeService.completeTask(
                pending.id(), new CompleteTaskRequest("APPROVED", comment), operatorId);
    }

    private FlowTaskResponse findPending(FlowInstanceDetailResponse detail, Long assigneeUserId) {
        if (detail == null || detail.timeline() == null) {
            return null;
        }
        return detail.timeline().stream()
                .filter(t -> WorkflowStatuses.TASK_PENDING.equals(t.status()))
                .filter(t -> assigneeUserId.equals(t.assigneeUserId()))
                .findFirst()
                .orElse(null);
    }

    private FlowTaskResponse findPendingAny(FlowInstanceDetailResponse detail) {
        if (detail == null || detail.timeline() == null) {
            return null;
        }
        return detail.timeline().stream()
                .filter(t -> WorkflowStatuses.TASK_PENDING.equals(t.status()))
                .findFirst()
                .orElse(null);
    }

    private static WorkflowDsl.WorkflowDslNode node(
            String code, String type, String name, String assigneeType, String assigneeRef, Integer slaHours) {
        return new WorkflowDsl.WorkflowDslNode(code, type, name, assigneeType, assigneeRef, slaHours);
    }

    private static WorkflowDsl.WorkflowDslEdge edge(String from, String to) {
        return new WorkflowDsl.WorkflowDslEdge(from, to);
    }
}
