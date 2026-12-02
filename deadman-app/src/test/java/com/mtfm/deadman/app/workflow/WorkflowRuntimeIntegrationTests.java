package com.mtfm.deadman.app.workflow;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;

import com.sun.net.httpserver.HttpServer;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.mtfm.deadman.extension.workflow.dsl.WorkflowDsl;
import com.mtfm.deadman.common.exception.BusinessException;
import com.mtfm.deadman.extension.workflow.models.request.AddSignTaskRequest;
import com.mtfm.deadman.extension.workflow.models.request.CcTaskRequest;
import com.mtfm.deadman.extension.workflow.models.request.CompleteTaskRequest;
import com.mtfm.deadman.extension.workflow.models.request.SkipOutboxRequest;
import com.mtfm.deadman.extension.workflow.models.request.StartInstanceRequest;
import com.mtfm.deadman.extension.workflow.models.request.TransferTaskRequest;
import com.mtfm.deadman.extension.workflow.models.response.FlowOutboxResponse;
import com.mtfm.deadman.extension.workflow.support.WorkflowErrorCodes;
import com.mtfm.deadman.common.page.PageParam;
import com.mtfm.deadman.common.page.PageResponse;
import com.mtfm.deadman.extension.workflow.entity.FlowOutbox;
import com.mtfm.deadman.extension.workflow.mapper.FlowOutboxMapper;
import com.mtfm.deadman.extension.workflow.runtime.WorkflowOutboxDispatcher;
import com.mtfm.deadman.component.process.service.ProcessDefinitionService;
import com.mtfm.deadman.extension.workflow.service.WorkflowRuntimeService;
import com.mtfm.deadman.extension.workflow.support.WorkflowStatuses;
import com.mtfm.deadman.component.process.archive.ArchiveSnapshotV2;
import com.mtfm.deadman.component.process.archive.WorkflowArchiveSnapshotFactory;
import com.mtfm.deadman.component.process.service.WorkflowArchiveService;
import com.mtfm.deadman.component.process.models.response.FlowArchiveDetailResponse;
import com.mtfm.deadman.component.process.publish.FlowDefChangeKinds;
import com.mtfm.deadman.component.process.models.response.FlowDefPublishLogResponse;
import com.mtfm.deadman.extension.workflow.models.response.FlowDefinitionDetailResponse;
import com.mtfm.deadman.extension.workflow.models.response.FlowInstanceDetailResponse;
import com.mtfm.deadman.extension.workflow.models.response.FlowInstanceSummaryResponse;
import com.mtfm.deadman.extension.workflow.models.response.FlowTaskResponse;
import com.mtfm.deadman.system.entity.SysDepartment;
import com.mtfm.deadman.system.entity.SysUserDepartment;
import com.mtfm.deadman.system.entity.UserBase;
import com.mtfm.deadman.system.mapper.SysDepartmentMapper;
import com.mtfm.deadman.system.mapper.SysUserDepartmentMapper;
import com.mtfm.deadman.system.mapper.UserBaseMapper;

/**
 * 流程引擎主路径集成测试：发布 → 发起 → 同意结束 / 驳回终态。
 */
@SpringBootTest(properties = {
        "deadman.bootstrap.admin-enabled=true",
        "deadman.bootstrap.super-admin-username=workflow-test-admin",
        "deadman.bootstrap.super-admin-password=WorkflowTest!1234",
        "deadman.plugin.workflow.enabled=true",
        "deadman.component.process.enabled=true",
        "deadman.support.admin-workflow.enabled=true",
        "deadman.plugin.workflow.service.outbox-running-timeout-seconds=1",
        "deadman.plugin.workflow.service.outbox-max-attempts=1",
        "deadman.plugin.workflow.service.allowed-hosts=127.0.0.1,localhost",
        "deadman.plugin.workflow.service.allow-private-hosts=true"
})
@ActiveProfiles("test")
@Import(WorkflowTestEventListeners.class)
class WorkflowRuntimeIntegrationTests {

    @BeforeEach
    void resetEventCounters() {
        WorkflowTestEventListeners.SERVICE_FAILS.set(0);
    }

    @Autowired
    private ProcessDefinitionService processDefinitionService;
    @Autowired
    private WorkflowRuntimeService runtimeService;
    @Autowired
    private WorkflowArchiveService archiveService;
    @Autowired
    private WorkflowOutboxDispatcher outboxDispatcher;
    @Autowired
    private com.mtfm.deadman.extension.workflow.runtime.WorkflowOutboxService outboxService;
    @Autowired
    private FlowOutboxMapper flowOutboxMapper;
    @Autowired
    private UserBaseMapper userBaseMapper;
    @Autowired
    private SysDepartmentMapper departmentMapper;
    @Autowired
    private SysUserDepartmentMapper userDepartmentMapper;

    @Test
    void publishStartApproveCompletes() {
        Long adminId = requireAdminId();
        FlowDefinitionDetailResponse published = publishSerial("wf_approve_ok", adminId);

        FlowInstanceDetailResponse started = runtimeService.start(
                new StartInstanceRequest(published.defKey(), "{\"days\":1}"), adminId);
        assertEquals(WorkflowStatuses.INSTANCE_RUNNING, started.status());
        assertEquals(1, started.timeline().size());
        FlowTaskResponse pending = started.timeline().getFirst();
        assertEquals(WorkflowStatuses.TASK_PENDING, pending.status());

        FlowInstanceDetailResponse done = runtimeService.completeTask(
                pending.id(), new CompleteTaskRequest(WorkflowStatuses.DECISION_APPROVED, "同意"), adminId);
        assertEquals(WorkflowStatuses.INSTANCE_COMPLETED, done.status());
        assertNotNull(done.endedAt());
        assertTrue(done.timeline().stream().anyMatch(t -> WorkflowStatuses.TASK_APPROVED.equals(t.status())));

        FlowArchiveDetailResponse archive = archiveService.getByInstanceId(done.id());
        assertEquals(WorkflowArchiveSnapshotFactory.SCHEMA_VERSION, archive.schemaVersion());
        assertEquals(WorkflowStatuses.INSTANCE_COMPLETED, archive.status());
        assertNotNull(archive.snapshot());
        assertTrue(archive.snapshot() instanceof ArchiveSnapshotV2);
        ArchiveSnapshotV2 snap = (ArchiveSnapshotV2) archive.snapshot();
        assertEquals(1, snap.timeline().size());
        assertTrue(snap.variables().stream().anyMatch(v -> "form".equals(v.key())));
        FlowArchiveDetailResponse rebuilt = archiveService.rebuild(done.id());
        assertEquals(archive.id(), rebuilt.id());
    }

    @Test
    void publishStartRejectEnds() {
        Long adminId = requireAdminId();
        FlowDefinitionDetailResponse published = publishSerial("wf_reject_ok", adminId);

        FlowInstanceDetailResponse started = runtimeService.start(
                new StartInstanceRequest(published.defKey(), null), adminId);
        FlowTaskResponse pending = started.timeline().getFirst();

        FlowInstanceDetailResponse rejected = runtimeService.completeTask(
                pending.id(), new CompleteTaskRequest(WorkflowStatuses.DECISION_REJECTED, "材料不足"), adminId);
        assertEquals(WorkflowStatuses.INSTANCE_REJECTED, rejected.status());
        assertNotNull(rejected.endedAt());
        assertEquals(WorkflowStatuses.TASK_REJECTED, rejected.timeline().getFirst().status());

        FlowArchiveDetailResponse archive = archiveService.getByInstanceId(rejected.id());
        assertEquals(WorkflowStatuses.INSTANCE_REJECTED, archive.status());
        assertEquals(WorkflowArchiveSnapshotFactory.SCHEMA_VERSION, archive.schemaVersion());
    }

    @Test
    void rejectToNodeRelocatesAndCompletes() {
        Long adminId = requireAdminId();
        FlowDefinitionDetailResponse published = publishRejectToNode("wf_reject_to", adminId);

        FlowInstanceDetailResponse started = runtimeService.start(
                new StartInstanceRequest(published.defKey(), null), adminId);
        FlowTaskResponse draftTask = started.timeline().stream()
                .filter(t -> "draft".equals(t.nodeCode()) && WorkflowStatuses.TASK_PENDING.equals(t.status()))
                .findFirst()
                .orElseThrow();
        FlowInstanceDetailResponse atMgr = runtimeService.completeTask(
                draftTask.id(),
                new CompleteTaskRequest(WorkflowStatuses.DECISION_APPROVED, "提交审批"),
                adminId);
        assertEquals("mgr", atMgr.currentNodeCode());
        FlowTaskResponse mgrTask = atMgr.timeline().stream()
                .filter(t -> "mgr".equals(t.nodeCode()) && WorkflowStatuses.TASK_PENDING.equals(t.status()))
                .findFirst()
                .orElseThrow();

        FlowInstanceDetailResponse bounced = runtimeService.completeTask(
                mgrTask.id(),
                new CompleteTaskRequest(WorkflowStatuses.DECISION_REJECTED, "请修改", "draft"),
                adminId);
        assertEquals(WorkflowStatuses.INSTANCE_RUNNING, bounced.status());
        assertEquals("draft", bounced.currentNodeCode());
        assertTrue(bounced.timeline().stream()
                .anyMatch(t -> "mgr".equals(t.nodeCode()) && WorkflowStatuses.TASK_REJECTED.equals(t.status())));
        FlowTaskResponse reDraft = bounced.timeline().stream()
                .filter(t -> "draft".equals(t.nodeCode()) && WorkflowStatuses.TASK_PENDING.equals(t.status()))
                .findFirst()
                .orElseThrow();

        FlowInstanceDetailResponse again = runtimeService.completeTask(
                reDraft.id(),
                new CompleteTaskRequest(WorkflowStatuses.DECISION_APPROVED, "已修改"),
                adminId);
        FlowTaskResponse mgrAgain = again.timeline().stream()
                .filter(t -> "mgr".equals(t.nodeCode()) && WorkflowStatuses.TASK_PENDING.equals(t.status()))
                .findFirst()
                .orElseThrow();
        FlowInstanceDetailResponse done = runtimeService.completeTask(
                mgrAgain.id(),
                new CompleteTaskRequest(WorkflowStatuses.DECISION_APPROVED, "通过"),
                adminId);
        assertEquals(WorkflowStatuses.INSTANCE_COMPLETED, done.status());
    }

    @Test
    void exclusiveGatewayRoutesByAmount() {
        Long adminId = requireAdminId();
        FlowDefinitionDetailResponse published = publishGateway("wf_gateway_amt", adminId);

        FlowInstanceDetailResponse high = runtimeService.start(
                new StartInstanceRequest(published.defKey(), "{\"amount\":5000}"), adminId);
        assertEquals("high", high.currentNodeCode());
        FlowInstanceDetailResponse highDone = runtimeService.completeTask(
                high.timeline().getFirst().id(),
                new CompleteTaskRequest(WorkflowStatuses.DECISION_APPROVED, "高额通过"),
                adminId);
        assertEquals(WorkflowStatuses.INSTANCE_COMPLETED, highDone.status());

        FlowInstanceDetailResponse low = runtimeService.start(
                new StartInstanceRequest(published.defKey(), "{\"amount\":200}"), adminId);
        assertEquals("low", low.currentNodeCode());
        FlowInstanceDetailResponse lowDone = runtimeService.completeTask(
                low.timeline().getFirst().id(),
                new CompleteTaskRequest(WorkflowStatuses.DECISION_APPROVED, "低额通过"),
                adminId);
        assertEquals(WorkflowStatuses.INSTANCE_COMPLETED, lowDone.status());
    }

    @Test
    void pageInstancesMineAfterStart() {
        Long adminId = requireAdminId();
        FlowDefinitionDetailResponse published = publishSerial("wf_page_mine", adminId);
        FlowInstanceDetailResponse started = runtimeService.start(
                new StartInstanceRequest(published.defKey(), "{\"note\":\"mine\"}"), adminId);

        PageParam query = new PageParam();
        query.setCurrent(1L);
        query.setSize(20L);
        PageResponse<FlowInstanceSummaryResponse> page =
                runtimeService.pageInstances(query, null, adminId, published.defKey());
        assertTrue(page.total() >= 1);
        assertTrue(page.records().stream().anyMatch(item -> item.id().equals(started.id())));
    }

    @Test
    void anyModeOneApproveCancelsPeer() {
        Long userA = requireAdminId();
        Long userB = ensurePeerUser("wf-peer-any");
        FlowDefinitionDetailResponse published = publishMultiApprove(
                "wf_any_ok", userA, userB, WorkflowStatuses.APPROVE_MODE_ANY);

        FlowInstanceDetailResponse started = runtimeService.start(
                new StartInstanceRequest(published.defKey(), null), userA);
        assertEquals(2, started.timeline().size());
        FlowTaskResponse taskA = started.timeline().stream()
                .filter(t -> userA.equals(t.assigneeUserId()))
                .findFirst()
                .orElseThrow();
        FlowInstanceDetailResponse done = runtimeService.completeTask(
                taskA.id(), new CompleteTaskRequest(WorkflowStatuses.DECISION_APPROVED, "或签通过"), userA);
        assertEquals(WorkflowStatuses.INSTANCE_COMPLETED, done.status());
        assertTrue(done.timeline().stream().anyMatch(t -> WorkflowStatuses.TASK_APPROVED.equals(t.status())));
        assertTrue(done.timeline().stream().anyMatch(t -> WorkflowStatuses.TASK_CANCELLED.equals(t.status())));
    }

    @Test
    void publishRecordsSemanticAuditAndSecondPublishDiffs() {
        Long adminId = requireAdminId();
        FlowDefinitionDetailResponse v1 = publishSerial("wf_audit_ok", adminId);
        PageParam query = new PageParam();
        query.setCurrent(1L);
        query.setSize(10L);
        PageResponse<FlowDefPublishLogResponse> logs = processDefinitionService.pagePublishLogs(v1.defKey(), query);
        assertEquals(1, logs.total());
        assertEquals(0, logs.records().getFirst().fromVersion());
        assertEquals(1, logs.records().getFirst().toVersion());
        assertTrue(logs.records().getFirst().changes().stream()
                .anyMatch(c -> FlowDefChangeKinds.NODE_ADDED.equals(c.kind())));

        WorkflowDsl nextDsl = new WorkflowDsl(
                new WorkflowDsl.WorkflowDslMeta("串行审批改名-" + v1.defKey(), "TEST", "NORMAL", v1.defKey()),
                List.of(
                        new WorkflowDsl.WorkflowDslNode("start", "START", "开始", null, null, null),
                        new WorkflowDsl.WorkflowDslNode(
                                "mgr", "APPROVE", "主管审批", "USER", String.valueOf(adminId), 48, "SINGLE"),
                        new WorkflowDsl.WorkflowDslNode("end", "END", "结束", null, null, null)),
                List.of(
                        new WorkflowDsl.WorkflowDslEdge("start", "mgr"),
                        new WorkflowDsl.WorkflowDslEdge("mgr", "end")));
        FlowDefinitionDetailResponse draft = processDefinitionService.createDraft(nextDsl);
        FlowDefinitionDetailResponse v2 = processDefinitionService.publish(draft.id(), adminId);
        assertEquals(2, v2.version());
        PageResponse<FlowDefPublishLogResponse> logs2 = processDefinitionService.pagePublishLogs(v1.defKey(), query);
        assertTrue(logs2.total() >= 2);
        FlowDefPublishLogResponse latest = logs2.records().stream()
                .filter(item -> Integer.valueOf(2).equals(item.toVersion()))
                .findFirst()
                .orElseThrow();
        assertEquals(1, latest.fromVersion());
        assertTrue(latest.changes().stream()
                .anyMatch(c -> FlowDefChangeKinds.META_TITLE_CHANGED.equals(c.kind())
                        || FlowDefChangeKinds.NODE_SLA_CHANGED.equals(c.kind())));
    }

    @Test
    void managerAssigneeResolvesStarterDeptLeader() {
        Long starter = requireAdminId();
        Long manager = ensurePeerUser("wf-dept-manager");
        bindPrimaryDeptWithManager(starter, manager, "wf_mgr_dept");

        WorkflowDsl dsl = new WorkflowDsl(
                new WorkflowDsl.WorkflowDslMeta("主管审批-wf_mgr", "TEST", "NORMAL", "wf_mgr_ok"),
                List.of(
                        new WorkflowDsl.WorkflowDslNode("start", "START", "开始", null, null, null),
                        new WorkflowDsl.WorkflowDslNode(
                                "leader", "APPROVE", "部门主管", "MANAGER", "STARTER", 24),
                        new WorkflowDsl.WorkflowDslNode("end", "END", "结束", null, null, null)),
                List.of(
                        new WorkflowDsl.WorkflowDslEdge("start", "leader"),
                        new WorkflowDsl.WorkflowDslEdge("leader", "end")));
        FlowDefinitionDetailResponse published = publish(dsl);

        FlowInstanceDetailResponse started = runtimeService.start(
                new StartInstanceRequest(published.defKey(), null), starter);
        assertEquals(1, started.timeline().size());
        assertEquals(manager, started.timeline().getFirst().assigneeUserId());
        assertEquals(WorkflowStatuses.TASK_PENDING, started.timeline().getFirst().status());

        FlowInstanceDetailResponse done = runtimeService.completeTask(
                started.timeline().getFirst().id(),
                new CompleteTaskRequest(WorkflowStatuses.DECISION_APPROVED, "主管通过"),
                manager);
        assertEquals(WorkflowStatuses.INSTANCE_COMPLETED, done.status());
    }

    @Test
    void transferMovesPendingToTargetThenCompletes() {
        Long userA = requireAdminId();
        Long userB = ensurePeerUser("wf-transfer-b");
        FlowDefinitionDetailResponse published = publishSerial("wf_transfer_ok", userA);

        FlowInstanceDetailResponse started = runtimeService.start(
                new StartInstanceRequest(published.defKey(), null), userA);
        FlowTaskResponse pending = started.timeline().getFirst();
        assertEquals(userA, pending.assigneeUserId());

        FlowInstanceDetailResponse transferred = runtimeService.transferTask(
                pending.id(),
                new TransferTaskRequest(String.valueOf(userB), "出差转办"),
                userA);
        assertEquals(WorkflowStatuses.INSTANCE_RUNNING, transferred.status());
        assertTrue(transferred.timeline().stream()
                .anyMatch(t -> WorkflowStatuses.TASK_TRANSFERRED.equals(t.status())
                        && userA.equals(t.assigneeUserId())));
        FlowTaskResponse nextPending = transferred.timeline().stream()
                .filter(t -> WorkflowStatuses.TASK_PENDING.equals(t.status()))
                .findFirst()
                .orElseThrow();
        assertEquals(userB, nextPending.assigneeUserId());
        assertEquals(pending.nodeCode(), nextPending.nodeCode());

        BusinessException blocked = assertThrows(
                BusinessException.class,
                () -> runtimeService.completeTask(
                        pending.id(),
                        new CompleteTaskRequest(WorkflowStatuses.DECISION_APPROVED, "旧任务"),
                        userA));
        assertEquals(WorkflowErrorCodes.WORKFLOW_TASK_NOT_PENDING, blocked.getCode());

        FlowInstanceDetailResponse done = runtimeService.completeTask(
                nextPending.id(),
                new CompleteTaskRequest(WorkflowStatuses.DECISION_APPROVED, "代办同意"),
                userB);
        assertEquals(WorkflowStatuses.INSTANCE_COMPLETED, done.status());
    }

    @Test
    void transferRejectsSelfTarget() {
        Long userA = requireAdminId();
        FlowDefinitionDetailResponse published = publishSerial("wf_transfer_self", userA);
        FlowInstanceDetailResponse started = runtimeService.start(
                new StartInstanceRequest(published.defKey(), null), userA);
        BusinessException ex = assertThrows(
                BusinessException.class,
                () -> runtimeService.transferTask(
                        started.timeline().getFirst().id(),
                        new TransferTaskRequest(String.valueOf(userA), "自转"),
                        userA));
        assertEquals(WorkflowErrorCodes.WORKFLOW_TRANSFER_TARGET_INVALID, ex.getCode());
    }

    @Test
    void addSignOnSerialSingleWaitsBothApprovals() {
        Long userA = requireAdminId();
        Long userB = ensurePeerUser("wf-addsign-b");
        FlowDefinitionDetailResponse published = publishSerial("wf_addsign_ok", userA);
        FlowInstanceDetailResponse started = runtimeService.start(
                new StartInstanceRequest(published.defKey(), null), userA);
        FlowTaskResponse pending = started.timeline().getFirst();

        FlowInstanceDetailResponse signed = runtimeService.addSignTask(
                pending.id(),
                new AddSignTaskRequest(List.of(String.valueOf(userB)), "请加签复核"),
                userA);
        assertEquals(2, signed.timeline().stream()
                .filter(t -> WorkflowStatuses.TASK_PENDING.equals(t.status()))
                .count());
        FlowTaskResponse signedTask = signed.timeline().stream()
                .filter(t -> userB.equals(t.assigneeUserId()))
                .findFirst()
                .orElseThrow();
        assertEquals(pending.id(), signedTask.sourceTaskId());

        FlowInstanceDetailResponse mid = runtimeService.completeTask(
                pending.id(),
                new CompleteTaskRequest(WorkflowStatuses.DECISION_APPROVED, "原办理人同意"),
                userA);
        assertEquals(WorkflowStatuses.INSTANCE_RUNNING, mid.status());
        assertEquals(1, mid.timeline().stream()
                .filter(t -> WorkflowStatuses.TASK_PENDING.equals(t.status()))
                .count());

        FlowInstanceDetailResponse done = runtimeService.completeTask(
                signedTask.id(),
                new CompleteTaskRequest(WorkflowStatuses.DECISION_APPROVED, "加签人同意"),
                userB);
        assertEquals(WorkflowStatuses.INSTANCE_COMPLETED, done.status());
    }

    @Test
    void addSignRejectsAnyMode() {
        Long userA = requireAdminId();
        Long userB = ensurePeerUser("wf-addsign-any-b");
        Long userC = ensurePeerUser("wf-addsign-any-c");
        FlowDefinitionDetailResponse published = publishMultiApprove(
                "wf_addsign_any", userA, userB, WorkflowStatuses.APPROVE_MODE_ANY);
        FlowInstanceDetailResponse started = runtimeService.start(
                new StartInstanceRequest(published.defKey(), null), userA);
        FlowTaskResponse taskA = started.timeline().stream()
                .filter(t -> userA.equals(t.assigneeUserId()))
                .findFirst()
                .orElseThrow();
        BusinessException ex = assertThrows(
                BusinessException.class,
                () -> runtimeService.addSignTask(
                        taskA.id(),
                        new AddSignTaskRequest(List.of(String.valueOf(userC)), "或签不可加签"),
                        userA));
        assertEquals(WorkflowErrorCodes.WORKFLOW_ADD_SIGN_TARGET_INVALID, ex.getCode());
    }

    @Test
    void ccCreatesUnreadThenReadWithoutAdvancing() {
        Long userA = requireAdminId();
        Long userB = ensurePeerUser("wf-cc-b");
        FlowDefinitionDetailResponse published = publishSerial("wf_cc_ok", userA);
        FlowInstanceDetailResponse started = runtimeService.start(
                new StartInstanceRequest(published.defKey(), null), userA);
        FlowTaskResponse pending = started.timeline().getFirst();

        FlowInstanceDetailResponse afterCc = runtimeService.ccTask(
                pending.id(),
                new CcTaskRequest(List.of(String.valueOf(userB)), "请知悉"),
                userA);
        assertEquals(WorkflowStatuses.INSTANCE_RUNNING, afterCc.status());
        assertTrue(afterCc.timeline().stream()
                .noneMatch(t -> WorkflowStatuses.TASK_KIND_CC.equals(t.taskKind())));
        assertEquals(1, afterCc.timeline().stream()
                .filter(t -> WorkflowStatuses.TASK_PENDING.equals(t.status()))
                .count());

        PageParam ccQuery = new PageParam();
        ccQuery.setCurrent(1L);
        ccQuery.setSize(20L);
        PageResponse<FlowTaskResponse> ccPage = runtimeService.pageMyTasks(
                userB, WorkflowStatuses.TASK_CC_UNREAD, WorkflowStatuses.TASK_KIND_CC, ccQuery);
        assertEquals(1, ccPage.records().size());
        FlowTaskResponse ccTask = ccPage.records().getFirst();
        assertEquals(WorkflowStatuses.TASK_KIND_CC, ccTask.taskKind());
        assertEquals(WorkflowStatuses.TASK_CC_UNREAD, ccTask.status());

        FlowTaskResponse read = runtimeService.readCcTask(ccTask.id(), userB);
        assertEquals(WorkflowStatuses.TASK_CC_READ, read.status());

        FlowInstanceDetailResponse done = runtimeService.completeTask(
                pending.id(),
                new CompleteTaskRequest(WorkflowStatuses.DECISION_APPROVED, "同意"),
                userA);
        assertEquals(WorkflowStatuses.INSTANCE_COMPLETED, done.status());
        FlowArchiveDetailResponse archive = archiveService.getByInstanceId(done.id());
        ArchiveSnapshotV2 snapshot = (ArchiveSnapshotV2) archive.snapshot();
        assertTrue(snapshot.timeline().stream()
                .noneMatch(t -> WorkflowStatuses.TASK_CC_UNREAD.equals(t.status())
                        || WorkflowStatuses.TASK_CC_READ.equals(t.status())));
    }

    @Test
    void rejectCancelsUnreadCcTasks() {
        Long userA = requireAdminId();
        Long userB = ensurePeerUser("wf-cc-reject-b");
        FlowDefinitionDetailResponse published = publishSerial("wf_cc_reject", userA);
        FlowInstanceDetailResponse started = runtimeService.start(
                new StartInstanceRequest(published.defKey(), null), userA);
        FlowTaskResponse pending = started.timeline().getFirst();
        runtimeService.ccTask(
                pending.id(),
                new CcTaskRequest(List.of(String.valueOf(userB)), "请知悉"),
                userA);

        FlowInstanceDetailResponse rejected = runtimeService.completeTask(
                pending.id(),
                new CompleteTaskRequest(WorkflowStatuses.DECISION_REJECTED, "驳回并清抄送"),
                userA);
        assertEquals(WorkflowStatuses.INSTANCE_REJECTED, rejected.status());
        PageParam ccQuery = new PageParam();
        ccQuery.setCurrent(1L);
        ccQuery.setSize(20L);
        PageResponse<FlowTaskResponse> unread = runtimeService.pageMyTasks(
                userB, WorkflowStatuses.TASK_CC_UNREAD, WorkflowStatuses.TASK_KIND_CC, ccQuery);
        assertEquals(0, unread.total());
        PageResponse<FlowTaskResponse> cancelled = runtimeService.pageMyTasks(
                userB, WorkflowStatuses.TASK_CC_CANCELLED, WorkflowStatuses.TASK_KIND_CC, ccQuery);
        assertEquals(1, cancelled.total());
        assertEquals(WorkflowStatuses.TASK_CC_CANCELLED, cancelled.records().getFirst().status());
    }

    @Test
    void inclusiveActivatesMatchedBranchesAndJoins() {
        Long userA = requireAdminId();
        Long userB = ensurePeerUser("wf-inc-b");
        Long userC = ensurePeerUser("wf-inc-c");
        FlowDefinitionDetailResponse published = publishInclusive("wf_inc_multi", userA, userB, userC);

        FlowInstanceDetailResponse started = runtimeService.start(
                new StartInstanceRequest(
                        published.defKey(), "{\"needLegal\":true,\"needFinance\":true}"),
                userA);
        assertEquals("inc", started.currentNodeCode());
        assertEquals(2, started.timeline().stream()
                .filter(t -> WorkflowStatuses.TASK_PENDING.equals(t.status()))
                .count());
        assertTrue(started.timeline().stream().anyMatch(t -> "legal".equals(t.nodeCode())));
        assertTrue(started.timeline().stream().anyMatch(t -> "finance".equals(t.nodeCode())));
        assertTrue(started.timeline().stream().noneMatch(t -> "fallback".equals(t.nodeCode())));

        FlowTaskResponse legal = started.timeline().stream()
                .filter(t -> "legal".equals(t.nodeCode()))
                .findFirst()
                .orElseThrow();
        FlowTaskResponse finance = started.timeline().stream()
                .filter(t -> "finance".equals(t.nodeCode()))
                .findFirst()
                .orElseThrow();
        FlowInstanceDetailResponse mid = runtimeService.completeTask(
                legal.id(),
                new CompleteTaskRequest(WorkflowStatuses.DECISION_APPROVED, "法务过"),
                userA);
        assertEquals(WorkflowStatuses.INSTANCE_RUNNING, mid.status());
        FlowInstanceDetailResponse done = runtimeService.completeTask(
                finance.id(),
                new CompleteTaskRequest(WorkflowStatuses.DECISION_APPROVED, "财务过"),
                userB);
        assertEquals(WorkflowStatuses.INSTANCE_COMPLETED, done.status());
    }

    @Test
    void inclusiveFallsBackToDefaultWhenNoMatch() {
        Long userA = requireAdminId();
        Long userB = ensurePeerUser("wf-inc-fb-b");
        Long userC = ensurePeerUser("wf-inc-fb-c");
        FlowDefinitionDetailResponse published = publishInclusive("wf_inc_default", userA, userB, userC);

        FlowInstanceDetailResponse started = runtimeService.start(
                new StartInstanceRequest(published.defKey(), "{\"needLegal\":false,\"needFinance\":false}"),
                userA);
        assertEquals(1, started.timeline().stream()
                .filter(t -> WorkflowStatuses.TASK_PENDING.equals(t.status()))
                .count());
        assertEquals("fallback", started.timeline().getFirst().nodeCode());
        FlowInstanceDetailResponse done = runtimeService.completeTask(
                started.timeline().getFirst().id(),
                new CompleteTaskRequest(WorkflowStatuses.DECISION_APPROVED, "兜底过"),
                userC);
        assertEquals(WorkflowStatuses.INSTANCE_COMPLETED, done.status());
    }

    @Test
    void parallelForkWaitsJoinThenCompletes() {
        Long userA = requireAdminId();
        Long userB = ensurePeerUser("wf-peer-parallel");
        FlowDefinitionDetailResponse published = publishParallel("wf_parallel_ok", userA, userB);

        FlowInstanceDetailResponse started = runtimeService.start(
                new StartInstanceRequest(published.defKey(), null), userA);
        assertEquals("fork", started.currentNodeCode());
        assertEquals(2, started.timeline().stream()
                .filter(t -> WorkflowStatuses.TASK_PENDING.equals(t.status()))
                .count());
        FlowTaskResponse taskA = started.timeline().stream()
                .filter(t -> "branch_a".equals(t.nodeCode()))
                .findFirst()
                .orElseThrow();
        FlowTaskResponse taskB = started.timeline().stream()
                .filter(t -> "branch_b".equals(t.nodeCode()))
                .findFirst()
                .orElseThrow();

        FlowInstanceDetailResponse mid = runtimeService.completeTask(
                taskA.id(),
                new CompleteTaskRequest(WorkflowStatuses.DECISION_APPROVED, "分支A"),
                userA);
        assertEquals(WorkflowStatuses.INSTANCE_RUNNING, mid.status());
        assertEquals("fork", mid.currentNodeCode());
        assertEquals(1, mid.timeline().stream()
                .filter(t -> WorkflowStatuses.TASK_PENDING.equals(t.status()))
                .count());

        FlowInstanceDetailResponse done = runtimeService.completeTask(
                taskB.id(),
                new CompleteTaskRequest(WorkflowStatuses.DECISION_APPROVED, "分支B"),
                userB);
        assertEquals(WorkflowStatuses.INSTANCE_COMPLETED, done.status());
        assertNotNull(done.endedAt());
    }

    @Test
    void parallelBranchesCompleteConcurrentlyWithoutStuck() throws Exception {
        Long userA = requireAdminId();
        Long userB = ensurePeerUser("wf-peer-parallel-race");
        FlowDefinitionDetailResponse published = publishParallel("wf_parallel_race", userA, userB);

        FlowInstanceDetailResponse started = runtimeService.start(
                new StartInstanceRequest(published.defKey(), null), userA);
        FlowTaskResponse taskA = started.timeline().stream()
                .filter(t -> "branch_a".equals(t.nodeCode()))
                .findFirst()
                .orElseThrow();
        FlowTaskResponse taskB = started.timeline().stream()
                .filter(t -> "branch_b".equals(t.nodeCode()))
                .findFirst()
                .orElseThrow();

        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch go = new CountDownLatch(1);
        AtomicReference<Exception> error = new AtomicReference<>();
        ExecutorService pool = Executors.newFixedThreadPool(2);
        try {
            Future<?> f1 = pool.submit(() -> {
                try {
                    ready.countDown();
                    go.await(5, TimeUnit.SECONDS);
                    runtimeService.completeTask(
                            taskA.id(),
                            new CompleteTaskRequest(WorkflowStatuses.DECISION_APPROVED, "并发A"),
                            userA);
                } catch (Exception ex) {
                    error.compareAndSet(null, ex);
                }
            });
            Future<?> f2 = pool.submit(() -> {
                try {
                    ready.countDown();
                    go.await(5, TimeUnit.SECONDS);
                    runtimeService.completeTask(
                            taskB.id(),
                            new CompleteTaskRequest(WorkflowStatuses.DECISION_APPROVED, "并发B"),
                            userB);
                } catch (Exception ex) {
                    error.compareAndSet(null, ex);
                }
            });
            assertTrue(ready.await(5, TimeUnit.SECONDS));
            go.countDown();
            f1.get(15, TimeUnit.SECONDS);
            f2.get(15, TimeUnit.SECONDS);
            if (error.get() != null) {
                throw error.get();
            }
        } finally {
            pool.shutdownNow();
        }

        FlowInstanceDetailResponse detail = runtimeService.getInstanceDetail(started.id());
        assertEquals(WorkflowStatuses.INSTANCE_COMPLETED, detail.status());
        assertNotNull(detail.endedAt());
    }

    @Test
    void parallelRejectCancelsSiblingBranch() {
        Long userA = requireAdminId();
        Long userB = ensurePeerUser("wf-peer-parallel-reject");
        FlowDefinitionDetailResponse published = publishParallel("wf_parallel_reject", userA, userB);

        FlowInstanceDetailResponse started = runtimeService.start(
                new StartInstanceRequest(published.defKey(), null), userA);
        FlowTaskResponse taskA = started.timeline().stream()
                .filter(t -> "branch_a".equals(t.nodeCode()))
                .findFirst()
                .orElseThrow();
        FlowInstanceDetailResponse rejected = runtimeService.completeTask(
                taskA.id(),
                new CompleteTaskRequest(WorkflowStatuses.DECISION_REJECTED, "并行否决"),
                userA);
        assertEquals(WorkflowStatuses.INSTANCE_REJECTED, rejected.status());
        assertTrue(rejected.timeline().stream()
                .anyMatch(t -> WorkflowStatuses.TASK_CANCELLED.equals(t.status())));
    }

    @Test
    void allModeRequiresBothApprovalsAndRejectVeto() {
        Long userA = requireAdminId();
        Long userB = ensurePeerUser("wf-peer-all");
        FlowDefinitionDetailResponse published = publishMultiApprove(
                "wf_all_ok", userA, userB, WorkflowStatuses.APPROVE_MODE_ALL);

        FlowInstanceDetailResponse started = runtimeService.start(
                new StartInstanceRequest(published.defKey(), null), userA);
        assertEquals(2, started.timeline().stream()
                .filter(t -> WorkflowStatuses.TASK_PENDING.equals(t.status()))
                .count());
        FlowTaskResponse taskA = started.timeline().stream()
                .filter(t -> userA.equals(t.assigneeUserId()))
                .findFirst()
                .orElseThrow();
        FlowTaskResponse taskB = started.timeline().stream()
                .filter(t -> userB.equals(t.assigneeUserId()))
                .findFirst()
                .orElseThrow();

        FlowInstanceDetailResponse mid = runtimeService.completeTask(
                taskA.id(), new CompleteTaskRequest(WorkflowStatuses.DECISION_APPROVED, "会签A"), userA);
        assertEquals(WorkflowStatuses.INSTANCE_RUNNING, mid.status());
        assertEquals(1, mid.timeline().stream()
                .filter(t -> WorkflowStatuses.TASK_PENDING.equals(t.status()))
                .count());

        FlowInstanceDetailResponse done = runtimeService.completeTask(
                taskB.id(), new CompleteTaskRequest(WorkflowStatuses.DECISION_APPROVED, "会签B"), userB);
        assertEquals(WorkflowStatuses.INSTANCE_COMPLETED, done.status());

        FlowDefinitionDetailResponse rejectDef = publishMultiApprove(
                "wf_all_reject", userA, userB, WorkflowStatuses.APPROVE_MODE_ALL);
        FlowInstanceDetailResponse rejectStarted = runtimeService.start(
                new StartInstanceRequest(rejectDef.defKey(), null), userA);
        FlowTaskResponse rejectTask = rejectStarted.timeline().stream()
                .filter(t -> userA.equals(t.assigneeUserId()))
                .findFirst()
                .orElseThrow();
        FlowInstanceDetailResponse rejected = runtimeService.completeTask(
                rejectTask.id(),
                new CompleteTaskRequest(WorkflowStatuses.DECISION_REJECTED, "一票否决"),
                userA);
        assertEquals(WorkflowStatuses.INSTANCE_REJECTED, rejected.status());
        assertTrue(rejected.timeline().stream()
                .anyMatch(t -> WorkflowStatuses.TASK_CANCELLED.equals(t.status())));
    }

    @Test
    void serviceWebhookThenApproveCompletes() throws IOException {
        Long adminId = requireAdminId();
        AtomicInteger hits = new AtomicInteger();
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/hook", exchange -> {
            hits.incrementAndGet();
            byte[] ok = "ok".getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(200, ok.length);
            try (OutputStream os = exchange.getResponseBody()) {
                os.write(ok);
            }
        });
        server.start();
        try {
            int port = server.getAddress().getPort();
            String config = "{\"url\":\"http://127.0.0.1:" + port + "/hook\",\"method\":\"POST\",\"timeoutMs\":3000}";
            FlowDefinitionDetailResponse published = publishServiceThenApprove("wf_service_ok", adminId, config);

            FlowInstanceDetailResponse started = runtimeService.start(
                    new StartInstanceRequest(published.defKey(), "{\"days\":2}"), adminId);
            assertEquals(0, hits.get());
            assertEquals(WorkflowStatuses.INSTANCE_RUNNING, started.status());
            assertEquals("hook", started.currentNodeCode());
            assertTrue(started.timeline().isEmpty());

            assertEquals(1, outboxDispatcher.dispatchDue());
            assertEquals(1, hits.get());
            FlowInstanceDetailResponse afterHook = runtimeService.getInstanceDetail(started.id());
            assertEquals("mgr", afterHook.currentNodeCode());
            FlowTaskResponse pending = afterHook.timeline().getFirst();
            FlowInstanceDetailResponse done = runtimeService.completeTask(
                    pending.id(),
                    new CompleteTaskRequest(WorkflowStatuses.DECISION_APPROVED, "同意"),
                    adminId);
            assertEquals(WorkflowStatuses.INSTANCE_COMPLETED, done.status());
            assertEquals(1, hits.get());
        } finally {
            server.stop(0);
        }
    }

    @Test
    void completeSameTaskTwiceConcurrentlyIsRejected() throws Exception {
        Long adminId = requireAdminId();
        FlowDefinitionDetailResponse published = publishSerial("wf_same_task_race", adminId);
        FlowInstanceDetailResponse started = runtimeService.start(
                new StartInstanceRequest(published.defKey(), null), adminId);
        FlowTaskResponse pending = started.timeline().getFirst();

        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch go = new CountDownLatch(1);
        AtomicInteger success = new AtomicInteger();
        AtomicInteger rejected = new AtomicInteger();
        AtomicReference<Exception> unexpected = new AtomicReference<>();
        ExecutorService pool = Executors.newFixedThreadPool(2);
        try {
            Runnable race = () -> {
                try {
                    ready.countDown();
                    go.await(5, TimeUnit.SECONDS);
                    runtimeService.completeTask(
                            pending.id(),
                            new CompleteTaskRequest(WorkflowStatuses.DECISION_APPROVED, "双击"),
                            adminId);
                    success.incrementAndGet();
                } catch (BusinessException ex) {
                    if (ex.getCode() == WorkflowErrorCodes.WORKFLOW_TASK_NOT_PENDING
                            || ex.getCode() == WorkflowErrorCodes.WORKFLOW_TOKEN_MISSING) {
                        rejected.incrementAndGet();
                    } else {
                        unexpected.compareAndSet(null, ex);
                    }
                } catch (Exception ex) {
                    unexpected.compareAndSet(null, ex);
                }
            };
            Future<?> f1 = pool.submit(race);
            Future<?> f2 = pool.submit(race);
            assertTrue(ready.await(5, TimeUnit.SECONDS));
            go.countDown();
            f1.get(15, TimeUnit.SECONDS);
            f2.get(15, TimeUnit.SECONDS);
            if (unexpected.get() != null) {
                throw unexpected.get();
            }
        } finally {
            pool.shutdownNow();
        }

        assertEquals(1, success.get());
        assertEquals(1, rejected.get());
        FlowInstanceDetailResponse done = runtimeService.getInstanceDetail(started.id());
        assertEquals(WorkflowStatuses.INSTANCE_COMPLETED, done.status());
        long approved = done.timeline().stream()
                .filter(t -> WorkflowStatuses.TASK_APPROVED.equals(t.status()))
                .count();
        assertEquals(1, approved);
    }

    @Test
    void serviceOutboxClaimIsCasSingleHttpHit() throws Exception {
        Long adminId = requireAdminId();
        AtomicInteger hits = new AtomicInteger();
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/hook", exchange -> {
            hits.incrementAndGet();
            byte[] ok = "ok".getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(200, ok.length);
            try (OutputStream os = exchange.getResponseBody()) {
                os.write(ok);
            }
        });
        server.start();
        try {
            int port = server.getAddress().getPort();
            String config = "{\"url\":\"http://127.0.0.1:" + port + "/hook\",\"method\":\"POST\",\"timeoutMs\":3000}";
            FlowDefinitionDetailResponse published = publishServiceThenApprove("wf_outbox_cas", adminId, config);
            FlowInstanceDetailResponse started = runtimeService.start(
                    new StartInstanceRequest(published.defKey(), null), adminId);
            Long outboxId = requireQueuedOutboxId(started.id());

            CountDownLatch ready = new CountDownLatch(2);
            CountDownLatch go = new CountDownLatch(1);
            AtomicReference<Exception> unexpected = new AtomicReference<>();
            ExecutorService pool = Executors.newFixedThreadPool(2);
            try {
                Runnable race = () -> {
                    try {
                        ready.countDown();
                        go.await(5, TimeUnit.SECONDS);
                        outboxDispatcher.processOne(outboxId);
                    } catch (Exception ex) {
                        // 一方认领失败直接返回；另一方推进过程中的业务异常可忽略
                        if (!(ex instanceof BusinessException)) {
                            unexpected.compareAndSet(null, ex);
                        }
                    }
                };
                Future<?> f1 = pool.submit(race);
                Future<?> f2 = pool.submit(race);
                assertTrue(ready.await(5, TimeUnit.SECONDS));
                go.countDown();
                f1.get(15, TimeUnit.SECONDS);
                f2.get(15, TimeUnit.SECONDS);
                if (unexpected.get() != null) {
                    throw unexpected.get();
                }
            } finally {
                pool.shutdownNow();
            }

            assertEquals(1, hits.get());
            FlowInstanceDetailResponse after = runtimeService.getInstanceDetail(started.id());
            assertEquals("mgr", after.currentNodeCode());
            assertEquals(1, after.timeline().stream()
                    .filter(t -> WorkflowStatuses.TASK_PENDING.equals(t.status()))
                    .count());
        } finally {
            server.stop(0);
        }
    }

    @Test
    void serviceOutboxStaleRunningReclaimedAndResumed() throws Exception {
        Long adminId = requireAdminId();
        AtomicInteger hits = new AtomicInteger();
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/hook", exchange -> {
            hits.incrementAndGet();
            byte[] ok = "ok".getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(200, ok.length);
            try (OutputStream os = exchange.getResponseBody()) {
                os.write(ok);
            }
        });
        server.start();
        try {
            int port = server.getAddress().getPort();
            String config = "{\"url\":\"http://127.0.0.1:" + port + "/hook\",\"method\":\"POST\",\"timeoutMs\":3000}";
            FlowDefinitionDetailResponse published = publishServiceThenApprove("wf_outbox_reclaim", adminId, config);
            FlowInstanceDetailResponse started = runtimeService.start(
                    new StartInstanceRequest(published.defKey(), null), adminId);
            Long outboxId = requireQueuedOutboxId(started.id());
            assertNotNull(outboxService.claim(outboxId));
            // 模拟发送中崩溃：保持 RUNNING，等待超时后由调度回收并重投
            Thread.sleep(1200);
            assertEquals(1, outboxDispatcher.dispatchDue());
            assertEquals(1, hits.get());
            FlowInstanceDetailResponse after = runtimeService.getInstanceDetail(started.id());
            assertEquals("mgr", after.currentNodeCode());
            FlowOutbox done = flowOutboxMapper.selectById(outboxId);
            assertEquals(WorkflowStatuses.OUTBOX_SUCCEEDED, done.getStatus());
        } finally {
            server.stop(0);
        }
    }

    @Test
    void serviceWebhookFailureKeepsInstanceParkedAtService() throws IOException {
        Long adminId = requireAdminId();
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/fail", exchange -> {
            byte[] body = "no".getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(500, body.length);
            try (OutputStream os = exchange.getResponseBody()) {
                os.write(body);
            }
        });
        server.start();
        try {
            int port = server.getAddress().getPort();
            String config = "{\"url\":\"http://127.0.0.1:" + port + "/fail\",\"method\":\"POST\",\"timeoutMs\":3000}";
            FlowDefinitionDetailResponse published = publishServiceThenApprove("wf_service_fail", adminId, config);
            FlowInstanceDetailResponse started = runtimeService.start(
                    new StartInstanceRequest(published.defKey(), "{\"x\":1}"), adminId);
            assertEquals(WorkflowStatuses.INSTANCE_RUNNING, started.status());
            assertEquals("hook", started.currentNodeCode());
            assertThrows(BusinessException.class, () -> outboxDispatcher.processOne(
                    requireQueuedOutboxId(started.id())));
            FlowInstanceDetailResponse still = runtimeService.getInstanceDetail(started.id());
            assertEquals(WorkflowStatuses.INSTANCE_RUNNING, still.status());
            assertEquals("hook", still.currentNodeCode());
            assertTrue(still.timeline().isEmpty());
        } finally {
            server.stop(0);
        }
    }

    @Test
    void serviceReturnsAmountThenGatewayRoutesByAmount() throws Exception {
        Long adminId = requireAdminId();
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/quota", exchange -> {
            byte[] body = "{\"data\":{\"amount\":5000}}".getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "application/json");
            exchange.sendResponseHeaders(200, body.length);
            try (OutputStream os = exchange.getResponseBody()) {
                os.write(body);
            }
        });
        server.start();
        try {
            int port = server.getAddress().getPort();
            String config = "{\"url\":\"http://127.0.0.1:" + port
                    + "/quota\",\"method\":\"POST\",\"timeoutMs\":3000,"
                    + "\"outputAs\":\"quota\",\"outputPath\":\"data\"}";
            WorkflowDsl dsl = new WorkflowDsl(
                    new WorkflowDsl.WorkflowDslMeta("服务驱动网关", "TEST", "NORMAL", "wf_svc_gw_amt"),
                    List.of(
                            new WorkflowDsl.WorkflowDslNode("start", "START", "开始", null, null, null),
                            new WorkflowDsl.WorkflowDslNode(
                                    "quota", "SERVICE", "查额度", null, null, null, null, config),
                            new WorkflowDsl.WorkflowDslNode("gw", "GATEWAY", "金额网关", null, null, null),
                            new WorkflowDsl.WorkflowDslNode(
                                    "high", "APPROVE", "高额", "USER", String.valueOf(adminId), 24),
                            new WorkflowDsl.WorkflowDslNode(
                                    "low", "APPROVE", "低额", "USER", String.valueOf(adminId), 24),
                            new WorkflowDsl.WorkflowDslNode("end", "END", "结束", null, null, null)),
                    List.of(
                            new WorkflowDsl.WorkflowDslEdge("start", "quota"),
                            new WorkflowDsl.WorkflowDslEdge("quota", "gw"),
                            new WorkflowDsl.WorkflowDslEdge(
                                    "gw", "high", "#vars['quota']['amount'] > 1000", false),
                            new WorkflowDsl.WorkflowDslEdge("gw", "low", null, true),
                            new WorkflowDsl.WorkflowDslEdge("high", "end"),
                            new WorkflowDsl.WorkflowDslEdge("low", "end")));
            FlowDefinitionDetailResponse published = publish(dsl);
            FlowInstanceDetailResponse started = runtimeService.start(
                    new StartInstanceRequest(published.defKey(), "{}"), adminId);
            assertEquals(1, outboxDispatcher.dispatchDue());
            FlowInstanceDetailResponse after = runtimeService.getInstanceDetail(started.id());
            assertEquals("high", after.currentNodeCode());
            assertEquals(1, after.timeline().size());
            assertEquals("high", after.timeline().getFirst().nodeCode());
        } finally {
            server.stop(0);
        }
    }

    @Test
    void serviceOutputPassedToNextService() throws Exception {
        Long adminId = requireAdminId();
        AtomicReference<String> secondBody = new AtomicReference<>();
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/first", exchange -> {
            byte[] body = "{\"data\":{\"limit\":88}}".getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(200, body.length);
            try (OutputStream os = exchange.getResponseBody()) {
                os.write(body);
            }
        });
        server.createContext("/second", exchange -> {
            byte[] req = exchange.getRequestBody().readAllBytes();
            secondBody.set(new String(req, StandardCharsets.UTF_8));
            byte[] body = "ok".getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(200, body.length);
            try (OutputStream os = exchange.getResponseBody()) {
                os.write(body);
            }
        });
        server.start();
        try {
            int port = server.getAddress().getPort();
            String firstConfig = "{\"url\":\"http://127.0.0.1:" + port
                    + "/first\",\"method\":\"POST\",\"timeoutMs\":3000,"
                    + "\"outputAs\":\"creditLimit\",\"outputPath\":\"data.limit\"}";
            String secondConfig = "{\"url\":\"http://127.0.0.1:" + port
                    + "/second\",\"method\":\"POST\",\"timeoutMs\":3000,"
                    + "\"shareVars\":[\"creditLimit\"],"
                    + "\"request\":{\"limit\":\"${creditLimit}\",\"from\":\"chain\"}}";
            WorkflowDsl dsl = new WorkflowDsl(
                    new WorkflowDsl.WorkflowDslMeta("服务串联", "TEST", "NORMAL", "wf_svc_chain"),
                    List.of(
                            new WorkflowDsl.WorkflowDslNode("start", "START", "开始", null, null, null),
                            new WorkflowDsl.WorkflowDslNode(
                                    "s1", "SERVICE", "第一服务", null, null, null, null, firstConfig),
                            new WorkflowDsl.WorkflowDslNode(
                                    "s2", "SERVICE", "第二服务", null, null, null, null, secondConfig),
                            new WorkflowDsl.WorkflowDslNode(
                                    "mgr", "APPROVE", "审批", "USER", String.valueOf(adminId), 24),
                            new WorkflowDsl.WorkflowDslNode("end", "END", "结束", null, null, null)),
                    List.of(
                            new WorkflowDsl.WorkflowDslEdge("start", "s1"),
                            new WorkflowDsl.WorkflowDslEdge("s1", "s2"),
                            new WorkflowDsl.WorkflowDslEdge("s2", "mgr"),
                            new WorkflowDsl.WorkflowDslEdge("mgr", "end")));
            FlowDefinitionDetailResponse published = publish(dsl);
            FlowInstanceDetailResponse started = runtimeService.start(
                    new StartInstanceRequest(published.defKey(), null), adminId);
            assertEquals(1, outboxDispatcher.dispatchDue());
            assertEquals(1, outboxDispatcher.dispatchDue());
            assertNotNull(secondBody.get());
            assertTrue(secondBody.get().contains("88"), secondBody.get());
            assertTrue(secondBody.get().contains("chain"), secondBody.get());
            FlowInstanceDetailResponse after = runtimeService.getInstanceDetail(started.id());
            assertEquals("mgr", after.currentNodeCode());
        } finally {
            server.stop(0);
        }
    }

    @Test
    void outboxFailedCanListRetryAndSkip() throws Exception {
        Long adminId = requireAdminId();
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/boom", exchange -> {
            byte[] body = "no".getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(500, body.length);
            try (OutputStream os = exchange.getResponseBody()) {
                os.write(body);
            }
        });
        server.start();
        try {
            int port = server.getAddress().getPort();
            String config = "{\"url\":\"http://127.0.0.1:" + port
                    + "/boom\",\"method\":\"POST\",\"timeoutMs\":3000}";
            FlowDefinitionDetailResponse published = publishServiceThenApprove("wf_outbox_ops", adminId, config);
            FlowInstanceDetailResponse started = runtimeService.start(
                    new StartInstanceRequest(published.defKey(), null), adminId);
            Long outboxId = requireQueuedOutboxId(started.id());
            assertThrows(BusinessException.class, () -> outboxDispatcher.processOne(outboxId));
            assertEquals(1, WorkflowTestEventListeners.SERVICE_FAILS.get());

            PageResponse<FlowOutboxResponse> failedPage =
                    runtimeService.pageOutbox(WorkflowStatuses.OUTBOX_FAILED, started.id(), new PageParam());
            assertEquals(1, failedPage.total());
            assertEquals(WorkflowStatuses.OUTBOX_FAILED, failedPage.records().getFirst().status());

            FlowOutboxResponse requeued = runtimeService.retryOutbox(outboxId);
            assertEquals(WorkflowStatuses.OUTBOX_QUEUED, requeued.status());
            assertThrows(BusinessException.class, () -> outboxDispatcher.processOne(outboxId));

            FlowInstanceDetailResponse skipped =
                    runtimeService.skipOutbox(outboxId, new SkipOutboxRequest("人工补偿推进"), adminId);
            assertEquals("mgr", skipped.currentNodeCode());
            assertTrue(skipped.timeline().stream()
                    .anyMatch(t -> WorkflowStatuses.TASK_KIND_SYSTEM.equals(t.taskKind())
                            && WorkflowStatuses.TASK_SKIPPED.equals(t.status())
                            && t.commentText() != null
                            && t.commentText().contains("人工补偿推进")));
            FlowOutbox done = flowOutboxMapper.selectById(outboxId);
            assertEquals(WorkflowStatuses.OUTBOX_SKIPPED, done.getStatus());
            assertTrue(done.getLastError().contains("SKIPPED"));
        } finally {
            server.stop(0);
        }
    }

    private Long requireQueuedOutboxId(Long instanceId) {
        FlowOutbox outbox = flowOutboxMapper.selectOne(new LambdaQueryWrapper<FlowOutbox>()
                .eq(FlowOutbox::getInstanceId, instanceId)
                .eq(FlowOutbox::getStatus, WorkflowStatuses.OUTBOX_QUEUED)
                .orderByDesc(FlowOutbox::getId)
                .last("LIMIT 1"));
        assertNotNull(outbox);
        return outbox.getId();
    }

    private FlowDefinitionDetailResponse publishServiceThenApprove(String defKey, Long assigneeUserId, String serviceConfig) {
        WorkflowDsl dsl = new WorkflowDsl(
                new WorkflowDsl.WorkflowDslMeta("服务回调-" + defKey, "TEST", "NORMAL", defKey),
                List.of(
                        new WorkflowDsl.WorkflowDslNode("start", "START", "开始", null, null, null),
                        new WorkflowDsl.WorkflowDslNode(
                                "hook", "SERVICE", "异步回调", null, null, null, null, serviceConfig),
                        new WorkflowDsl.WorkflowDslNode(
                                "mgr", "APPROVE", "主管审批", "USER", String.valueOf(assigneeUserId), 24),
                        new WorkflowDsl.WorkflowDslNode("end", "END", "结束", null, null, null)),
                List.of(
                        new WorkflowDsl.WorkflowDslEdge("start", "hook"),
                        new WorkflowDsl.WorkflowDslEdge("hook", "mgr"),
                        new WorkflowDsl.WorkflowDslEdge("mgr", "end")));
        return publish(dsl);
    }

    private FlowDefinitionDetailResponse publishSerial(String defKey, Long assigneeUserId) {
        WorkflowDsl dsl = new WorkflowDsl(
                new WorkflowDsl.WorkflowDslMeta("串行审批-" + defKey, "TEST", "NORMAL", defKey),
                List.of(
                        new WorkflowDsl.WorkflowDslNode("start", "START", "开始", null, null, null),
                        new WorkflowDsl.WorkflowDslNode(
                                "mgr", "APPROVE", "主管审批", "USER", String.valueOf(assigneeUserId), 24),
                        new WorkflowDsl.WorkflowDslNode("end", "END", "结束", null, null, null)),
                List.of(
                        new WorkflowDsl.WorkflowDslEdge("start", "mgr"),
                        new WorkflowDsl.WorkflowDslEdge("mgr", "end")));
        return publish(dsl);
    }

    private FlowDefinitionDetailResponse publishRejectToNode(String defKey, Long assigneeUserId) {
        String uid = String.valueOf(assigneeUserId);
        String rejectConfig = "{\"rejectTargets\":[\"draft\"]}";
        WorkflowDsl dsl = new WorkflowDsl(
                new WorkflowDsl.WorkflowDslMeta("退回重提-" + defKey, "TEST", "NORMAL", defKey),
                List.of(
                        new WorkflowDsl.WorkflowDslNode("start", "START", "开始", null, null, null),
                        new WorkflowDsl.WorkflowDslNode(
                                "draft", "APPROVE", "起草", "USER", uid, 24, "SINGLE", null),
                        new WorkflowDsl.WorkflowDslNode(
                                "mgr", "APPROVE", "主管", "USER", uid, 24, "SINGLE", rejectConfig),
                        new WorkflowDsl.WorkflowDslNode("end", "END", "结束", null, null, null)),
                List.of(
                        new WorkflowDsl.WorkflowDslEdge("start", "draft"),
                        new WorkflowDsl.WorkflowDslEdge("draft", "mgr"),
                        new WorkflowDsl.WorkflowDslEdge("mgr", "end")));
        return publish(dsl);
    }

    private FlowDefinitionDetailResponse publishMultiApprove(
            String defKey, Long userA, Long userB, String approveMode) {
        String refs = userA + "," + userB;
        WorkflowDsl dsl = new WorkflowDsl(
                new WorkflowDsl.WorkflowDslMeta("多人审批-" + defKey, "TEST", "NORMAL", defKey),
                List.of(
                        new WorkflowDsl.WorkflowDslNode("start", "START", "开始", null, null, null),
                        new WorkflowDsl.WorkflowDslNode(
                                "committee", "APPROVE", "委员会", "USER", refs, 24, approveMode),
                        new WorkflowDsl.WorkflowDslNode("end", "END", "结束", null, null, null)),
                List.of(
                        new WorkflowDsl.WorkflowDslEdge("start", "committee"),
                        new WorkflowDsl.WorkflowDslEdge("committee", "end")));
        return publish(dsl);
    }

    private FlowDefinitionDetailResponse publishInclusive(
            String defKey, Long legalUser, Long financeUser, Long fallbackUser) {
        WorkflowDsl dsl = new WorkflowDsl(
                new WorkflowDsl.WorkflowDslMeta("包含网关-" + defKey, "TEST", "NORMAL", defKey),
                List.of(
                        new WorkflowDsl.WorkflowDslNode("start", "START", "开始", null, null, null),
                        new WorkflowDsl.WorkflowDslNode("inc", "INCLUSIVE", "包含网关", null, null, null),
                        new WorkflowDsl.WorkflowDslNode(
                                "legal", "APPROVE", "法务", "USER", String.valueOf(legalUser), 24),
                        new WorkflowDsl.WorkflowDslNode(
                                "finance", "APPROVE", "财务", "USER", String.valueOf(financeUser), 24),
                        new WorkflowDsl.WorkflowDslNode(
                                "fallback", "APPROVE", "兜底", "USER", String.valueOf(fallbackUser), 24),
                        new WorkflowDsl.WorkflowDslNode("join", "JOIN", "汇合", null, null, null),
                        new WorkflowDsl.WorkflowDslNode("end", "END", "结束", null, null, null)),
                List.of(
                        new WorkflowDsl.WorkflowDslEdge("start", "inc"),
                        new WorkflowDsl.WorkflowDslEdge(
                                "inc", "legal", "#form['needLegal'] == true", false),
                        new WorkflowDsl.WorkflowDslEdge(
                                "inc", "finance", "#form['needFinance'] == true", false),
                        new WorkflowDsl.WorkflowDslEdge("inc", "fallback", null, true),
                        new WorkflowDsl.WorkflowDslEdge("legal", "join"),
                        new WorkflowDsl.WorkflowDslEdge("finance", "join"),
                        new WorkflowDsl.WorkflowDslEdge("fallback", "join"),
                        new WorkflowDsl.WorkflowDslEdge("join", "end")));
        return publish(dsl);
    }

    private FlowDefinitionDetailResponse publishParallel(String defKey, Long userA, Long userB) {
        WorkflowDsl dsl = new WorkflowDsl(
                new WorkflowDsl.WorkflowDslMeta("并行审批-" + defKey, "TEST", "NORMAL", defKey),
                List.of(
                        new WorkflowDsl.WorkflowDslNode("start", "START", "开始", null, null, null),
                        new WorkflowDsl.WorkflowDslNode("fork", "PARALLEL", "并行分叉", null, null, null),
                        new WorkflowDsl.WorkflowDslNode(
                                "branch_a", "APPROVE", "并行A", "USER", String.valueOf(userA), 24),
                        new WorkflowDsl.WorkflowDslNode(
                                "branch_b", "APPROVE", "并行B", "USER", String.valueOf(userB), 24),
                        new WorkflowDsl.WorkflowDslNode("join", "JOIN", "汇合", null, null, null),
                        new WorkflowDsl.WorkflowDslNode("end", "END", "结束", null, null, null)),
                List.of(
                        new WorkflowDsl.WorkflowDslEdge("start", "fork"),
                        new WorkflowDsl.WorkflowDslEdge("fork", "branch_a"),
                        new WorkflowDsl.WorkflowDslEdge("fork", "branch_b"),
                        new WorkflowDsl.WorkflowDslEdge("branch_a", "join"),
                        new WorkflowDsl.WorkflowDslEdge("branch_b", "join"),
                        new WorkflowDsl.WorkflowDslEdge("join", "end")));
        return publish(dsl);
    }

    private FlowDefinitionDetailResponse publishGateway(String defKey, Long assigneeUserId) {
        String uid = String.valueOf(assigneeUserId);
        WorkflowDsl dsl = new WorkflowDsl(
                new WorkflowDsl.WorkflowDslMeta("网关分流-" + defKey, "TEST", "NORMAL", defKey),
                List.of(
                        new WorkflowDsl.WorkflowDslNode("start", "START", "开始", null, null, null),
                        new WorkflowDsl.WorkflowDslNode("gw", "GATEWAY", "金额网关", null, null, null),
                        new WorkflowDsl.WorkflowDslNode("high", "APPROVE", "高额审批", "USER", uid, 24),
                        new WorkflowDsl.WorkflowDslNode("low", "APPROVE", "低额审批", "USER", uid, 24),
                        new WorkflowDsl.WorkflowDslNode("end", "END", "结束", null, null, null)),
                List.of(
                        new WorkflowDsl.WorkflowDslEdge("start", "gw"),
                        new WorkflowDsl.WorkflowDslEdge("gw", "high", "#form['amount'] > 1000", false),
                        new WorkflowDsl.WorkflowDslEdge("gw", "low", null, true),
                        new WorkflowDsl.WorkflowDslEdge("high", "end"),
                        new WorkflowDsl.WorkflowDslEdge("low", "end")));
        return publish(dsl);
    }

    private FlowDefinitionDetailResponse publish(WorkflowDsl dsl) {
        FlowDefinitionDetailResponse draft = processDefinitionService.createDraft(dsl);
        assertEquals(WorkflowStatuses.DEF_DRAFT, draft.status());
        FlowDefinitionDetailResponse published = processDefinitionService.publish(draft.id());
        assertEquals(WorkflowStatuses.DEF_PUBLISHED, published.status());
        assertEquals(1, published.version());
        return published;
    }

    private Long requireAdminId() {
        UserBase admin = userBaseMapper.selectOne(new LambdaQueryWrapper<UserBase>()
                .eq(UserBase::getNickname, "系统管理员")
                .last("LIMIT 1"));
        if (admin == null) {
            admin = userBaseMapper.selectOne(new LambdaQueryWrapper<UserBase>().last("LIMIT 1"));
        }
        assertNotNull(admin, "测试库中应存在引导管理员用户");
        return admin.getId();
    }

    private Long ensurePeerUser(String nickname) {
        UserBase existing = userBaseMapper.selectOne(new LambdaQueryWrapper<UserBase>()
                .eq(UserBase::getNickname, nickname)
                .last("LIMIT 1"));
        if (existing != null) {
            return existing.getId();
        }
        UserBase peer = UserBase.builder()
                .userCode("WFPEER" + System.nanoTime())
                .nickname(nickname)
                .status(1)
                .build();
        userBaseMapper.insert(peer);
        assertNotNull(peer.getId());
        return peer.getId();
    }

    private void bindPrimaryDeptWithManager(Long memberUserId, Long managerUserId, String deptCode) {
        SysDepartment existing = departmentMapper.selectOne(new LambdaQueryWrapper<SysDepartment>()
                .eq(SysDepartment::getDeptCode, deptCode)
                .last("LIMIT 1"));
        SysDepartment dept = existing;
        if (dept == null) {
            dept = SysDepartment.builder()
                    .deptCode(deptCode)
                    .deptName("流程测试部门-" + deptCode)
                    .kind("department")
                    .sortOrder(0)
                    .status(1)
                    .managerUserId(managerUserId)
                    .build();
            departmentMapper.insert(dept);
        } else {
            dept.setManagerUserId(managerUserId);
            departmentMapper.updateById(dept);
        }
        assertNotNull(dept.getId());

        Long linkCount = userDepartmentMapper.selectCount(new LambdaQueryWrapper<SysUserDepartment>()
                .eq(SysUserDepartment::getUserId, memberUserId)
                .eq(SysUserDepartment::getDeptId, dept.getId()));
        if (linkCount == null || linkCount == 0) {
            userDepartmentMapper.insert(SysUserDepartment.builder()
                    .userId(memberUserId)
                    .deptId(dept.getId())
                    .isPrimary(1)
                    .build());
        } else {
            SysUserDepartment link = userDepartmentMapper.selectOne(new LambdaQueryWrapper<SysUserDepartment>()
                    .eq(SysUserDepartment::getUserId, memberUserId)
                    .eq(SysUserDepartment::getDeptId, dept.getId())
                    .last("LIMIT 1"));
            link.setIsPrimary(1);
            userDepartmentMapper.updateById(link);
        }
    }
}
