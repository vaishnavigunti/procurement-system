package com.infosys.procurement_system.approval;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.infosys.procurement_system.TestData;
import com.infosys.procurement_system.approvalworkflow.ApprovalWorkflowStep;
import com.infosys.procurement_system.audit.AuditAction;
import com.infosys.procurement_system.audit.AuditService;
import com.infosys.procurement_system.common.CurrentUserProvider;
import com.infosys.procurement_system.common.exception.BadRequestException;
import com.infosys.procurement_system.common.exception.ForbiddenOperationException;
import com.infosys.procurement_system.department.Department;
import com.infosys.procurement_system.requisition.Requisition;
import com.infosys.procurement_system.requisition.RequisitionRepository;
import com.infosys.procurement_system.requisition.RequisitionStatus;
import com.infosys.procurement_system.role.Role;
import com.infosys.procurement_system.user.User;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

/** Business rules of the approval chain: who may decide, in which order, and what each decision does. */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class ApprovalServiceTest {

    @Mock ApprovalRepository approvalRepository;
    @Mock RequisitionRepository requisitionRepository;
    @Mock AuditService auditService;
    @Mock CurrentUserProvider currentUserProvider;
    @InjectMocks ApprovalService service;

    User asha;
    User ravi;
    User meena;
    User financeManager;
    Requisition requisition;
    Approval first;
    Approval second;

    @BeforeEach
    void setUp() {
        Role employee = TestData.role(1, "EMPLOYEE");
        Role manager = TestData.role(2, "MANAGER");
        Role head = TestData.role(3, "DEPARTMENT_HEAD");
        Department it = TestData.department(1, "Information Technology", "1000000");
        Department finance = TestData.department(2, "Finance", "500000");

        asha = TestData.user(1, "Asha Employee", employee, it);
        ravi = TestData.user(2, "Ravi Manager", manager, it);
        meena = TestData.user(3, "Meena Head", head, it);
        financeManager = TestData.user(4, "Fiona Manager", manager, finance);

        requisition = TestData.requisition(10L, "PR-2026-00010", "Laptops", asha, RequisitionStatus.PENDING_APPROVAL, "80000");
        ApprovalWorkflowStep step1 = TestData.step(1, 1, manager);
        ApprovalWorkflowStep step2 = TestData.step(2, 2, head);
        first = TestData.approval(1, requisition, step1, 1, ApprovalStatus.PENDING);
        second = TestData.approval(2, requisition, step2, 1, ApprovalStatus.PENDING);

        when(requisitionRepository.findById(10L)).thenReturn(Optional.of(requisition));
        when(approvalRepository.findByRequisitionIdOrderByRoundNumberAscWorkflowStepStepOrderAsc(10L))
                .thenReturn(List.of(first, second));
    }

    private void actAs(User user) {
        when(currentUserProvider.requireCurrentUser()).thenReturn(user);
    }

    @Test
    void managerApprovalMovesTheRequisitionToTheNextStep() {
        actAs(ravi);
        when(approvalRepository.findNextPendingApproval(anyLong(), anyInt()))
                .thenReturn(Optional.of(first), Optional.of(second));

        service.approve(10L, new ApprovalDecisionRequest("Looks fine"));

        assertThat(first.getStatus()).isEqualTo(ApprovalStatus.APPROVED);
        assertThat(first.getDecidedBy()).isSameAs(ravi);
        assertThat(first.getComments()).isEqualTo("Looks fine");
        assertThat(requisition.getStatus()).isEqualTo(RequisitionStatus.PENDING_APPROVAL);
        assertThat(requisition.getCurrentStep()).isEqualTo(2);
        verify(auditService).record(eq("REQUISITION"), eq(10L), eq(AuditAction.APPROVED), contains("Step 1"));
    }

    @Test
    void finalApprovalMarksTheRequisitionApproved() {
        actAs(meena);
        when(approvalRepository.findNextPendingApproval(anyLong(), anyInt()))
                .thenReturn(Optional.of(second), Optional.empty());

        service.approve(10L, new ApprovalDecisionRequest(null));

        assertThat(second.getStatus()).isEqualTo(ApprovalStatus.APPROVED);
        assertThat(requisition.getStatus()).isEqualTo(RequisitionStatus.APPROVED);
        verify(auditService).record(eq("REQUISITION"), eq(10L), eq(AuditAction.APPROVED), contains("fully approved"));
    }

    @Test
    void nobodyCanDecideOnTheirOwnRequisition() {
        requisition.setRequester(ravi);
        actAs(ravi);
        when(approvalRepository.findNextPendingApproval(anyLong(), anyInt())).thenReturn(Optional.of(first));

        assertThatThrownBy(() -> service.approve(10L, new ApprovalDecisionRequest("self approval")))
                .isInstanceOf(ForbiddenOperationException.class)
                .hasMessageContaining("own requisition");
        assertThat(first.getStatus()).isEqualTo(ApprovalStatus.PENDING);
    }

    @Test
    void aRoleThatDoesNotMatchTheCurrentStepIsRefused() {
        actAs(meena); // the department head tries to act on step 1, which belongs to the manager
        when(approvalRepository.findNextPendingApproval(anyLong(), anyInt())).thenReturn(Optional.of(first));

        assertThatThrownBy(() -> service.approve(10L, new ApprovalDecisionRequest("skipping ahead")))
                .isInstanceOf(ForbiddenOperationException.class)
                .hasMessageContaining("MANAGER");
        assertThat(first.getStatus()).isEqualTo(ApprovalStatus.PENDING);
        assertThat(second.getStatus()).isEqualTo(ApprovalStatus.PENDING);
        verify(auditService, never()).record(any(), any(), any(), any());
    }

    @Test
    void aManagerFromAnotherDepartmentIsRefused() {
        actAs(financeManager);
        when(approvalRepository.findNextPendingApproval(anyLong(), anyInt())).thenReturn(Optional.of(first));

        assertThatThrownBy(() -> service.approve(10L, new ApprovalDecisionRequest("not mine")))
                .isInstanceOf(ForbiddenOperationException.class)
                .hasMessageContaining("own department");
    }

    @Test
    void rejectingNeedsAComment() {
        actAs(ravi);

        assertThatThrownBy(() -> service.reject(10L, new ApprovalDecisionRequest("  ")))
                .isInstanceOf(BadRequestException.class);
        assertThatThrownBy(() -> service.returnToRequester(10L, new ApprovalDecisionRequest(null)))
                .isInstanceOf(BadRequestException.class);
        assertThat(requisition.getStatus()).isEqualTo(RequisitionStatus.PENDING_APPROVAL);
    }

    @Test
    void rejectingStopsTheWholeChain() {
        actAs(ravi);
        when(approvalRepository.findNextPendingApproval(anyLong(), anyInt())).thenReturn(Optional.of(first));

        service.reject(10L, new ApprovalDecisionRequest("Too expensive"));

        assertThat(first.getStatus()).isEqualTo(ApprovalStatus.REJECTED);
        assertThat(second.getStatus()).isEqualTo(ApprovalStatus.CANCELLED);
        assertThat(requisition.getStatus()).isEqualTo(RequisitionStatus.REJECTED);
        verify(auditService).record(eq("REQUISITION"), eq(10L), eq(AuditAction.REJECTED), contains("Too expensive"));
    }

    @Test
    void returningSendsTheRequisitionBackAndCancelsTheRemainingSteps() {
        actAs(ravi);
        when(approvalRepository.findNextPendingApproval(anyLong(), anyInt())).thenReturn(Optional.of(first));

        service.returnToRequester(10L, new ApprovalDecisionRequest("Please add quotes"));

        assertThat(first.getStatus()).isEqualTo(ApprovalStatus.RETURNED);
        assertThat(second.getStatus()).isEqualTo(ApprovalStatus.CANCELLED);
        assertThat(requisition.getStatus()).isEqualTo(RequisitionStatus.RETURNED);
    }

    @Test
    void onlyPendingRequisitionsCanBeDecided() {
        requisition.setStatus(RequisitionStatus.APPROVED);
        actAs(ravi);

        assertThatThrownBy(() -> service.approve(10L, new ApprovalDecisionRequest(null)))
                .hasMessageContaining("not PENDING_APPROVAL");
    }
}
