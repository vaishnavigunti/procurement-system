package com.infosys.procurement_system.requisition;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.infosys.procurement_system.TestData;
import com.infosys.procurement_system.approval.Approval;
import com.infosys.procurement_system.approval.ApprovalRepository;
import com.infosys.procurement_system.approval.ApprovalStatus;
import com.infosys.procurement_system.approvalworkflow.ApprovalWorkflow;
import com.infosys.procurement_system.approvalworkflow.ApprovalWorkflowRepository;
import com.infosys.procurement_system.audit.AuditAction;
import com.infosys.procurement_system.audit.AuditService;
import com.infosys.procurement_system.category.Category;
import com.infosys.procurement_system.category.CategoryRepository;
import com.infosys.procurement_system.common.CurrentUserProvider;
import com.infosys.procurement_system.common.exception.BadRequestException;
import com.infosys.procurement_system.common.exception.ConflictException;
import com.infosys.procurement_system.common.exception.ForbiddenOperationException;
import com.infosys.procurement_system.department.Department;
import com.infosys.procurement_system.role.Role;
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

/** Submit, budget check, resubmission rounds and cancellation of requisitions. */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class RequisitionServiceTest {

    @Mock RequisitionRepository requisitionRepository;
    @Mock RequisitionItemRepository itemRepository;
    @Mock CategoryRepository categoryRepository;
    @Mock ApprovalWorkflowRepository workflowRepository;
    @Mock ApprovalRepository approvalRepository;
    @Mock AuditService auditService;
    @Mock CurrentUserProvider currentUserProvider;
    @InjectMocks RequisitionService service;

    Department it;
    User asha;
    User ravi;
    User admin;
    Requisition requisition;
    ApprovalWorkflow workflow;

    @BeforeEach
    void setUp() {
        Role employee = TestData.role(1, "EMPLOYEE");
        Role manager = TestData.role(2, "MANAGER");
        Role head = TestData.role(3, "DEPARTMENT_HEAD");
        Role adminRole = TestData.role(4, "ADMIN");
        it = TestData.department(1, "Information Technology", "1000000");
        asha = TestData.user(1, "Asha Employee", employee, it);
        ravi = TestData.user(2, "Ravi Manager", manager, it);
        admin = TestData.user(3, "Admin User", adminRole, it);

        Category hardware = TestData.category(1, "IT Hardware");
        requisition = TestData.requisition(5L, "PR-2026-00005", "Laptops", asha, RequisitionStatus.DRAFT, "80000.00");
        TestData.addItem(requisition, 1, hardware, "Laptop", 2, "40000");

        workflow = TestData.workflow(2, "Medium value", TestData.step(1, 1, manager), TestData.step(2, 2, head));

        when(currentUserProvider.requireCurrentUser()).thenReturn(asha);
        when(requisitionRepository.findById(5L)).thenReturn(Optional.of(requisition));
        when(workflowRepository.findMatchingWorkflow(any())).thenReturn(workflow);
        when(requisitionRepository.sumCommittedAmount(anyLong(), any(), any(), anyLong())).thenReturn(BigDecimal.ZERO);
        when(approvalRepository.findByRequisitionIdOrderByRoundNumberAscWorkflowStepStepOrderAsc(5L)).thenReturn(List.of());
    }

    @Test
    void submitPicksTheWorkflowAndCreatesOneApprovalPerStep() {
        service.submit(5L, new RequisitionSubmitRequest("  Team onboarding  "));

        assertThat(requisition.getStatus()).isEqualTo(RequisitionStatus.PENDING_APPROVAL);
        assertThat(requisition.getWorkflow()).isSameAs(workflow);
        assertThat(requisition.getCurrentStep()).isEqualTo(1);
        assertThat(requisition.getJustification()).isEqualTo("Team onboarding");
        assertThat(requisition.getSubmittedAt()).isNotNull();

        ArgumentCaptor<Approval> saved = ArgumentCaptor.forClass(Approval.class);
        verify(approvalRepository, times(2)).save(saved.capture());
        assertThat(saved.getAllValues()).extracting(Approval::getRoundNumber).containsOnly(1);
        assertThat(saved.getAllValues()).extracting(Approval::getStatus).containsOnly(ApprovalStatus.PENDING);
        verify(auditService).record(eq("REQUISITION"), eq(5L), eq(AuditAction.SUBMITTED), contains("Medium value"));
    }

    @Test
    void submitIsRefusedWhenTheDepartmentBudgetWouldBeExceeded() {
        it.setAnnualBudget(new BigDecimal("100000"));
        when(requisitionRepository.sumCommittedAmount(anyLong(), any(), any(), anyLong()))
                .thenReturn(new BigDecimal("50000"));

        assertThatThrownBy(() -> service.submit(5L, new RequisitionSubmitRequest("Need them")))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("budget exceeded");
        assertThat(requisition.getStatus()).isEqualTo(RequisitionStatus.DRAFT);
        verify(approvalRepository, never()).save(any());
    }

    @Test
    void submitIsAllowedWhenSpendFitsExactlyIntoTheBudget() {
        it.setAnnualBudget(new BigDecimal("130000"));
        when(requisitionRepository.sumCommittedAmount(anyLong(), any(), any(), anyLong()))
                .thenReturn(new BigDecimal("50000"));

        service.submit(5L, new RequisitionSubmitRequest("Fits the budget"));

        assertThat(requisition.getStatus()).isEqualTo(RequisitionStatus.PENDING_APPROVAL);
    }

    @Test
    void submitIsRefusedWhenNoWorkflowCoversTheAmount() {
        when(workflowRepository.findMatchingWorkflow(any())).thenReturn(null);

        assertThatThrownBy(() -> service.submit(5L, new RequisitionSubmitRequest("No chain")))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("No active approval workflow");
    }

    @Test
    void onlyTheRequesterCanSubmit() {
        when(currentUserProvider.requireCurrentUser()).thenReturn(ravi);

        assertThatThrownBy(() -> service.submit(5L, new RequisitionSubmitRequest("Not mine")))
                .isInstanceOf(ForbiddenOperationException.class);
    }

    @Test
    void aRequisitionWithoutItemsCannotBeSubmitted() {
        requisition.getItems().clear();

        assertThatThrownBy(() -> service.submit(5L, new RequisitionSubmitRequest("Empty")))
                .isInstanceOf(BadRequestException.class);
    }

    @Test
    void aRequisitionThatIsAlreadyPendingCannotBeSubmittedAgain() {
        requisition.setStatus(RequisitionStatus.PENDING_APPROVAL);

        assertThatThrownBy(() -> service.submit(5L, new RequisitionSubmitRequest("Twice")))
                .isInstanceOf(ConflictException.class);
    }

    @Test
    void resubmittingAfterAReturnStartsANewRound() {
        requisition.setStatus(RequisitionStatus.RETURNED);
        Approval earlier = TestData.approval(9, requisition, workflow.getSteps().get(0), 1, ApprovalStatus.RETURNED);
        when(approvalRepository.findByRequisitionIdOrderByRoundNumberAscWorkflowStepStepOrderAsc(5L))
                .thenReturn(List.of(earlier));

        service.submit(5L, new RequisitionSubmitRequest("Quotes attached"));

        ArgumentCaptor<Approval> saved = ArgumentCaptor.forClass(Approval.class);
        verify(approvalRepository, times(2)).save(saved.capture());
        assertThat(saved.getAllValues()).extracting(Approval::getRoundNumber).containsOnly(2);
        assertThat(requisition.getStatus()).isEqualTo(RequisitionStatus.PENDING_APPROVAL);
    }

    @Test
    void cancellingAPendingRequisitionCancelsItsWaitingApprovals() {
        requisition.setStatus(RequisitionStatus.PENDING_APPROVAL);
        Approval waiting = TestData.approval(9, requisition, workflow.getSteps().get(0), 1, ApprovalStatus.PENDING);
        when(approvalRepository.findByRequisitionIdOrderByRoundNumberAscWorkflowStepStepOrderAsc(5L))
                .thenReturn(List.of(waiting));

        service.cancel(5L, new RequisitionCancelRequest("No longer needed"));

        assertThat(requisition.getStatus()).isEqualTo(RequisitionStatus.CANCELLED);
        assertThat(requisition.getCancelReason()).isEqualTo("No longer needed");
        assertThat(waiting.getStatus()).isEqualTo(ApprovalStatus.CANCELLED);
    }

    @Test
    void anotherEmployeeCannotCancelButAnAdminCan() {
        requisition.setStatus(RequisitionStatus.PENDING_APPROVAL);

        when(currentUserProvider.requireCurrentUser()).thenReturn(ravi);
        assertThatThrownBy(() -> service.cancel(5L, new RequisitionCancelRequest("meddling")))
                .isInstanceOf(ForbiddenOperationException.class);

        when(currentUserProvider.requireCurrentUser()).thenReturn(admin);
        service.cancel(5L, new RequisitionCancelRequest("Admin clean-up"));
        assertThat(requisition.getStatus()).isEqualTo(RequisitionStatus.CANCELLED);
    }

    @Test
    void anApprovedRequisitionCannotBeCancelled() {
        requisition.setStatus(RequisitionStatus.APPROVED);

        assertThatThrownBy(() -> service.cancel(5L, new RequisitionCancelRequest("too late")))
                .isInstanceOf(ConflictException.class);
    }
}
