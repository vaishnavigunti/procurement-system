package com.infosys.procurement_system;

import com.infosys.procurement_system.approval.Approval;
import com.infosys.procurement_system.approval.ApprovalStatus;
import com.infosys.procurement_system.approvalworkflow.ApprovalWorkflow;
import com.infosys.procurement_system.approvalworkflow.ApprovalWorkflowStep;
import com.infosys.procurement_system.category.Category;
import com.infosys.procurement_system.department.Department;
import com.infosys.procurement_system.requisition.Requisition;
import com.infosys.procurement_system.requisition.RequisitionItem;
import com.infosys.procurement_system.requisition.RequisitionStatus;
import com.infosys.procurement_system.role.Role;
import com.infosys.procurement_system.user.User;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

/** Small builders so each test can set up its data in one line. Nothing here touches a database. */
public final class TestData {

    private TestData() {
    }

    public static Role role(long id, String name) {
        Role role = new Role();
        role.setId(id);
        role.setName(name);
        return role;
    }

    public static Department department(long id, String name, String annualBudget) {
        Department department = new Department();
        department.setId(id);
        department.setCode(name.substring(0, 2).toUpperCase());
        department.setName(name);
        department.setAnnualBudget(new BigDecimal(annualBudget));
        return department;
    }

    public static User user(long id, String fullName, Role role, Department department) {
        User user = new User();
        user.setId(id);
        user.setFullName(fullName);
        user.setEmail(fullName.toLowerCase().replace(' ', '.') + "@test.local");
        user.setPasswordHash("hash");
        user.setRole(role);
        user.setDepartment(department);
        return user;
    }

    public static Category category(long id, String name) {
        Category category = new Category();
        category.setId(id);
        category.setName(name);
        return category;
    }

    public static Requisition requisition(long id, String number, String title, User requester,
                                          RequisitionStatus status, String total) {
        Requisition requisition = new Requisition();
        requisition.setId(id);
        requisition.setRequisitionNumber(number);
        requisition.setTitle(title);
        requisition.setRequester(requester);
        requisition.setDepartment(requester.getDepartment());
        requisition.setStatus(status);
        requisition.setTotalAmount(new BigDecimal(total));
        return requisition;
    }

    /** Adds an item to the requisition and returns it. */
    public static RequisitionItem addItem(Requisition requisition, long id, Category category, String name,
                                          int quantity, String unitPrice) {
        RequisitionItem item = new RequisitionItem();
        item.setId(id);
        item.setRequisition(requisition);
        item.setCategory(category);
        item.setItemName(name);
        item.setQuantity(quantity);
        item.setUnit("NOS");
        item.setEstimatedUnitPrice(new BigDecimal(unitPrice));
        requisition.getItems().add(item);
        return item;
    }

    public static ApprovalWorkflowStep step(long id, int order, Role approverRole) {
        ApprovalWorkflowStep step = new ApprovalWorkflowStep();
        step.setId(id);
        step.setStepOrder(order);
        step.setApproverRole(approverRole);
        return step;
    }

    public static ApprovalWorkflow workflow(long id, String name, ApprovalWorkflowStep... steps) {
        ApprovalWorkflow workflow = new ApprovalWorkflow();
        workflow.setId(id);
        workflow.setName(name);
        workflow.setSteps(new ArrayList<>(List.of(steps)));
        for (ApprovalWorkflowStep step : steps) {
            step.setWorkflow(workflow);
        }
        return workflow;
    }

    public static Approval approval(long id, Requisition requisition, ApprovalWorkflowStep step, int round,
                                    ApprovalStatus status) {
        Approval approval = new Approval();
        approval.setId(id);
        approval.setRequisition(requisition);
        approval.setWorkflowStep(step);
        approval.setRoundNumber(round);
        approval.setStatus(status);
        return approval;
    }
}
