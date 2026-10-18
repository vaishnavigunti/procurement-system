package com.infosys.procurement_system.chatbot;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.infosys.procurement_system.TestData;
import com.infosys.procurement_system.approval.ApprovalService;
import com.infosys.procurement_system.approvalworkflow.ApprovalWorkflow;
import com.infosys.procurement_system.approvalworkflow.ApprovalWorkflowRepository;
import com.infosys.procurement_system.audit.AuditAction;
import com.infosys.procurement_system.audit.AuditService;
import com.infosys.procurement_system.common.CurrentUserProvider;
import com.infosys.procurement_system.common.PageResponse;
import com.infosys.procurement_system.common.exception.ForbiddenOperationException;
import com.infosys.procurement_system.department.Department;
import com.infosys.procurement_system.purchaseorder.PurchaseOrderRepository;
import com.infosys.procurement_system.purchaseorder.PurchaseOrderService;
import com.infosys.procurement_system.requisition.Requisition;
import com.infosys.procurement_system.requisition.RequisitionRepository;
import com.infosys.procurement_system.requisition.RequisitionResponse;
import com.infosys.procurement_system.requisition.RequisitionService;
import com.infosys.procurement_system.requisition.RequisitionStatus;
import com.infosys.procurement_system.user.User;
import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

/** The chatbot must answer helpfully, never change data, and never reveal records the user cannot see. */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class ChatbotServiceTest {

    @Mock RequisitionService requisitionService;
    @Mock RequisitionRepository requisitionRepository;
    @Mock PurchaseOrderService purchaseOrderService;
    @Mock PurchaseOrderRepository purchaseOrderRepository;
    @Mock ApprovalService approvalService;
    @Mock ApprovalWorkflowRepository workflowRepository;
    @Mock AuditService auditService;
    @Mock CurrentUserProvider currentUserProvider;
    @InjectMocks ChatbotService service;

    Department it;
    User asha;

    @BeforeEach
    void setUp() {
        it = TestData.department(1, "Information Technology", "1000000");
        asha = TestData.user(1, "Asha Employee", TestData.role(1, "EMPLOYEE"), it);
        when(currentUserProvider.requireCurrentUser()).thenReturn(asha);
        when(requisitionService.list(any(), any(), any())).thenReturn(new PageResponse<>(List.of(), 0, 5, 0L, 0));
    }

    private ChatResponse ask(String message) {
        return service.ask(new ChatRequest(message));
    }

    @Test
    void greetsTheUserByFirstName() {
        ChatResponse response = ask("hello");

        assertThat(response.intent()).isEqualTo("GREETING");
        assertThat(response.reply()).contains("Asha");
    }

    @Test
    void explainsHowToCreateARequisition() {
        assertThat(ask("How do I create a requisition?").intent()).isEqualTo("FAQ_CREATE_REQUISITION");
    }

    @Test
    void everySuggestedQuestionGetsARealAnswer() {
        for (String role : List.of("EMPLOYEE", "MANAGER", "DEPARTMENT_HEAD", "FINANCE_HEAD", "PROCUREMENT_OFFICER", "ADMIN")) {
            User user = TestData.user(9, "Test User", TestData.role(9, role), it);
            when(currentUserProvider.requireCurrentUser()).thenReturn(user);
            for (String question : service.suggestionsFor(user)) {
                assertThat(ask(question).intent())
                        .as("%s should understand: %s", role, question)
                        .isNotEqualTo("UNKNOWN");
            }
        }
    }

    @Test
    void refusesToApproveOrChangeAnything() {
        ChatResponse response = ask("approve PR-2026-00001");

        assertThat(response.intent()).isEqualTo("ACTION_NOT_ALLOWED");
        verifyNoInteractions(approvalService, requisitionService, purchaseOrderService);
    }

    @Test
    void listsTheApprovalChainForAnAmount() {
        ApprovalWorkflow workflow = TestData.workflow(2, "Medium value",
                TestData.step(1, 2, TestData.role(3, "DEPARTMENT_HEAD")),
                TestData.step(2, 1, TestData.role(2, "MANAGER")));
        workflow.setMinAmount(new BigDecimal("50000"));
        workflow.setMaxAmount(new BigDecimal("200000"));
        when(workflowRepository.findMatchingWorkflow(any())).thenReturn(workflow);

        ChatResponse response = ask("What approvals does 80,000 need?");

        ArgumentCaptor<BigDecimal> amount = ArgumentCaptor.forClass(BigDecimal.class);
        verify(workflowRepository).findMatchingWorkflow(amount.capture());
        assertThat(amount.getValue()).isEqualByComparingTo("80000");
        assertThat(response.intent()).isEqualTo("APPROVAL_CHAIN");
        assertThat(response.reply()).contains("Medium value");
        assertThat(response.reply().indexOf("1. Manager")).isLessThan(response.reply().indexOf("2. Department Head"));
    }

    @Test
    void understandsShortAmountsLikeFiftyK() {
        ask("approvals for 50k");

        ArgumentCaptor<BigDecimal> amount = ArgumentCaptor.forClass(BigDecimal.class);
        verify(workflowRepository).findMatchingWorkflow(amount.capture());
        assertThat(amount.getValue()).isEqualByComparingTo("50000");
    }

    @Test
    void reportsTheStatusOfARequisitionTheUserMayView() {
        Requisition requisition = TestData.requisition(2L, "PR-2026-00002", "Chairs", asha,
                RequisitionStatus.PENDING_APPROVAL, "15000");
        when(requisitionRepository.findByRequisitionNumber("PR-2026-00002")).thenReturn(Optional.of(requisition));
        when(requisitionService.get(2L)).thenReturn(RequisitionResponse.from(requisition));

        ChatResponse response = ask("what is the status of pr-2026-00002?");

        assertThat(response.intent()).isEqualTo("REQUISITION_STATUS");
        assertThat(response.reply()).contains("PR-2026-00002", "Chairs", "PENDING_APPROVAL");
    }

    @Test
    void doesNotRevealARequisitionTheUserMayNotView() {
        User other = TestData.user(8, "Someone Else", TestData.role(1, "EMPLOYEE"), it);
        Requisition secret = TestData.requisition(3L, "PR-2026-00003", "Secret project", other,
                RequisitionStatus.APPROVED, "999999");
        when(requisitionRepository.findByRequisitionNumber("PR-2026-00003")).thenReturn(Optional.of(secret));
        when(requisitionService.get(3L)).thenThrow(new ForbiddenOperationException("not allowed"));

        ChatResponse hidden = ask("status of PR-2026-00003");
        ChatResponse missing = ask("status of PR-2026-00404");

        assertThat(hidden.reply()).doesNotContain("Secret project").doesNotContain("999");
        assertThat(hidden.reply()).contains("could not find");
        assertThat(missing.reply()).contains("could not find");
    }

    @Test
    void writesQuestionsItCannotAnswerToTheAuditTrail() {
        ChatResponse response = ask("what is the capital of France");

        assertThat(response.intent()).isEqualTo("UNKNOWN");
        verify(auditService).record(eq("CHATBOT"), eq(1L), eq(AuditAction.CHATBOT_UNANSWERED),
                eq("what is the capital of France"));
    }

    @Test
    void answeredQuestionsAreNotLoggedAsUnanswered() {
        ask("How does the approval process work?");

        verify(auditService, never()).record(any(), any(), eq(AuditAction.CHATBOT_UNANSWERED), any());
    }
}
