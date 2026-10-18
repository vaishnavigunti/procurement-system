package com.infosys.procurement_system.chatbot;

import com.infosys.procurement_system.approval.ApprovalResponse;
import com.infosys.procurement_system.approval.ApprovalService;
import com.infosys.procurement_system.approval.ApprovalStatus;
import com.infosys.procurement_system.approvalworkflow.ApprovalWorkflow;
import com.infosys.procurement_system.approvalworkflow.ApprovalWorkflowRepository;
import com.infosys.procurement_system.approvalworkflow.ApprovalWorkflowStep;
import com.infosys.procurement_system.audit.AuditAction;
import com.infosys.procurement_system.audit.AuditService;
import com.infosys.procurement_system.common.CurrentUserProvider;
import com.infosys.procurement_system.common.exception.ForbiddenOperationException;
import com.infosys.procurement_system.purchaseorder.PurchaseOrder;
import com.infosys.procurement_system.purchaseorder.PurchaseOrderRepository;
import com.infosys.procurement_system.purchaseorder.PurchaseOrderResponse;
import com.infosys.procurement_system.purchaseorder.PurchaseOrderService;
import com.infosys.procurement_system.requisition.Requisition;
import com.infosys.procurement_system.requisition.RequisitionRepository;
import com.infosys.procurement_system.requisition.RequisitionResponse;
import com.infosys.procurement_system.requisition.RequisitionService;
import com.infosys.procurement_system.user.User;
import java.math.BigDecimal;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Rule-based procurement assistant. It answers procedure questions from a fixed knowledge base and looks up
 * records ONLY through the normal services, so it can never show anything the logged-in user could not already
 * see. It cannot change data: approvals, cancellations and every other action stay in the workflow screens.
 * To add an AI model later, call it in {@link #fallback} and keep everything else as it is.
 */
@Service
@RequiredArgsConstructor
@Transactional
public class ChatbotService {

    private static final Pattern REQUISITION_NO = Pattern.compile("\\bPR-\\d{4}-\\d{3,6}\\b", Pattern.CASE_INSENSITIVE);
    private static final Pattern PURCHASE_ORDER_NO = Pattern.compile("\\bPO-\\d{4}-\\d{3,6}\\b", Pattern.CASE_INSENSITIVE);
    private static final Pattern ACTION = Pattern.compile(
            "^(please\\s+|can you\\s+|could you\\s+)?(approve|reject|cancel|return|submit|issue|close|delete|confirm|receive|pay)\\b.*",
            Pattern.CASE_INSENSITIVE);
    private static final Pattern GREETING = Pattern.compile(
            "^(hi|hello|hey|good morning|good afternoon|good evening|namaste|help|what can you do)\\b.*", Pattern.CASE_INSENSITIVE);
    private static final Pattern AMOUNT = Pattern.compile(
            "(\\d[\\d,]*(?:\\.\\d+)?)\\s*(k|lakh|lakhs|lac|lacs|crore|crores)?\\b", Pattern.CASE_INSENSITIVE);

    private final RequisitionService requisitionService;
    private final RequisitionRepository requisitionRepository;
    private final PurchaseOrderService purchaseOrderService;
    private final PurchaseOrderRepository purchaseOrderRepository;
    private final ApprovalService approvalService;
    private final ApprovalWorkflowRepository workflowRepository;
    private final AuditService auditService;
    private final CurrentUserProvider currentUserProvider;

    public ChatResponse ask(ChatRequest request) {
        User me = currentUserProvider.requireCurrentUser();
        String text = request.message().trim();
        String lower = text.toLowerCase(Locale.ROOT);

        Matcher requisitionNo = REQUISITION_NO.matcher(text);
        Matcher purchaseOrderNo = PURCHASE_ORDER_NO.matcher(text);
        boolean hasRequisition = requisitionNo.find();
        boolean hasPurchaseOrder = purchaseOrderNo.find();

        if ((hasRequisition || hasPurchaseOrder) && ACTION.matcher(text).matches()) {
            return reply("ACTION_NOT_ALLOWED", me, """
                    I can only read information, I cannot approve, reject, cancel or change anything. \
                    Those actions follow the approval workflow and must be done by you on the Requisitions, Approvals \
                    or Purchase orders screens. I can tell you the current status, though.""");
        }
        if (hasRequisition) {
            return requisitionStatus(me, requisitionNo.group().toUpperCase(Locale.ROOT));
        }
        if (hasPurchaseOrder) {
            return purchaseOrderStatus(me, purchaseOrderNo.group().toUpperCase(Locale.ROOT));
        }
        if (containsAny(lower, "my requisition", "my request", "my purchase request", "my pending request", "my drafts")) {
            return myRequisitions(me);
        }
        if (containsAny(lower, "waiting for my approval", "my approvals", "pending approvals", "pending for me",
                "to approve", "needs my approval", "awaiting my approval", "approval inbox")) {
            return myApprovals(me);
        }
        if (containsAny(lower, "approval", "approve", "workflow", "sign off", "sign-off", "authoris", "authoriz")) {
            Optional<BigDecimal> amount = findAmount(text);
            if (amount.isPresent()) {
                return approvalChainFor(me, amount.get());
            }
        }
        if (GREETING.matcher(text).matches()) {
            return reply("GREETING", me, "Hello " + firstName(me) + "! I can explain the procurement process, "
                    + "check the status of a requisition or purchase order you can access, show what is waiting for "
                    + "your approval, and tell you which approvals an amount needs. What would you like to know?");
        }
        Optional<ChatbotKnowledge.Faq> faq = ChatbotKnowledge.find(lower);
        if (faq.isPresent()) {
            return reply("FAQ_" + faq.get().topic(), me, faq.get().answer());
        }
        return fallback(me, text);
    }

    public List<String> suggestionsFor(User me) {
        return starterSuggestions(me.getRole().getName());
    }

    // ---------------------------------------------------------------- record lookups

    private ChatResponse requisitionStatus(User me, String number) {
        Optional<Long> id = requisitionRepository.findByRequisitionNumber(number).map(Requisition::getId);
        if (id.isEmpty()) {
            return notVisible("REQUISITION_STATUS", me, number);
        }
        try {
            RequisitionResponse r = requisitionService.get(id.get());
            StringBuilder sb = new StringBuilder();
            sb.append(r.requisitionNumber()).append(" \"").append(r.title()).append("\"\n")
              .append("Status: ").append(r.status()).append('\n')
              .append("Requested by: ").append(r.requesterName()).append(", ").append(r.departmentName()).append('\n')
              .append("Total: ").append(money(r.totalAmount())).append('\n');
            if (r.workflowName() != null) {
                sb.append("Workflow: ").append(r.workflowName()).append('\n');
            }
            switch (r.status()) {
                case PENDING_APPROVAL -> {
                    Optional<ApprovalResponse> waiting = requisitionService.approvalHistory(id.get()).stream()
                            .filter(a -> a.status() == ApprovalStatus.PENDING)
                            .min(Comparator.comparing(ApprovalResponse::stepOrder));
                    waiting.ifPresent(a -> sb.append("Waiting for: ").append(prettyRole(a.approverRole()))
                            .append(" (step ").append(a.stepOrder()).append(")\n"));
                }
                case APPROVED -> sb.append("Fully approved. Procurement can now create a purchase order.\n");
                case RETURNED -> sb.append("Sent back for changes. Edit it and submit again.\n");
                case CANCELLED -> sb.append("Cancelled: ").append(r.cancelReason()).append('\n');
                case CONVERTED -> sb.append("A purchase order has been created from it.\n");
                default -> { }
            }
            return reply("REQUISITION_STATUS", me, sb.toString().trim());
        } catch (ForbiddenOperationException ex) {
            return notVisible("REQUISITION_STATUS", me, number);
        }
    }

    private ChatResponse purchaseOrderStatus(User me, String number) {
        Optional<Long> id = purchaseOrderRepository
                .findOne((root, query, cb) -> cb.equal(root.get("poNumber"), number))
                .map(PurchaseOrder::getId);
        if (id.isEmpty()) {
            return notVisible("PURCHASE_ORDER_STATUS", me, number);
        }
        try {
            PurchaseOrderResponse po = purchaseOrderService.get(id.get());
            StringBuilder sb = new StringBuilder();
            sb.append(po.poNumber()).append(" for requisition ").append(po.requisitionNumber()).append('\n')
              .append("Status: ").append(po.status()).append('\n')
              .append("Total: ").append(money(po.totalAmount())).append('\n')
              .append("Goods received: ").append(po.fulfillmentPercent()).append("%\n");
            if (po.expectedDeliveryDate() != null) {
                sb.append("Expected delivery: ").append(po.expectedDeliveryDate()).append('\n');
            }
            if (po.confirmedDeliveryDate() != null) {
                sb.append("Supplier confirmed delivery for: ").append(po.confirmedDeliveryDate()).append('\n');
            }
            return reply("PURCHASE_ORDER_STATUS", me, sb.toString().trim());
        } catch (ForbiddenOperationException ex) {
            return notVisible("PURCHASE_ORDER_STATUS", me, number);
        }
    }

    private ChatResponse myRequisitions(User me) {
        var page = requisitionService.list(null, true, PageRequest.of(0, 5, Sort.by(Sort.Direction.DESC, "id")));
        if (page.content().isEmpty()) {
            return reply("MY_REQUISITIONS", me, "You have not raised any requisitions yet. Ask me "
                    + "\"How do I create a requisition?\" to get started.");
        }
        StringBuilder sb = new StringBuilder("Your latest requisitions (").append(page.totalElements()).append(" in total):\n");
        for (RequisitionResponse r : page.content()) {
            sb.append("- ").append(r.requisitionNumber()).append(" \"").append(r.title()).append("\": ")
              .append(r.status()).append(", ").append(money(r.totalAmount())).append('\n');
        }
        return reply("MY_REQUISITIONS", me, sb.toString().trim());
    }

    private ChatResponse myApprovals(User me) {
        List<ApprovalResponse> pending = approvalService.pendingForMe();
        if (pending.isEmpty()) {
            return reply("MY_APPROVALS", me, "Nothing is waiting for your approval right now.");
        }
        StringBuilder sb = new StringBuilder(pending.size() == 1
                ? "1 requisition is waiting for your approval:\n"
                : pending.size() + " requisitions are waiting for your approval:\n");
        pending.stream().limit(5).forEach(a -> sb.append("- ").append(a.requisitionNumber()).append(" \"")
                .append(a.title()).append("\" from ").append(a.requesterName()).append(", ")
                .append(money(a.totalAmount())).append('\n'));
        if (pending.size() > 5) {
            sb.append("...and ").append(pending.size() - 5).append(" more on the Approvals screen.");
        }
        return reply("MY_APPROVALS", me, sb.toString().trim());
    }

    private ChatResponse approvalChainFor(User me, BigDecimal amount) {
        ApprovalWorkflow workflow = workflowRepository.findMatchingWorkflow(amount);
        if (workflow == null) {
            return reply("APPROVAL_CHAIN", me, "No active approval workflow covers " + money(amount)
                    + ". Please contact an administrator.");
        }
        StringBuilder sb = new StringBuilder(money(amount)).append(" falls under the \"").append(workflow.getName())
                .append("\" workflow (from ").append(money(workflow.getMinAmount())).append(workflow.getMaxAmount() == null
                        ? " and above" : " up to below " + money(workflow.getMaxAmount())).append(").\nApprovals needed, in order:\n");
        workflow.getSteps().stream()
                .sorted(Comparator.comparing(ApprovalWorkflowStep::getStepOrder))
                .forEach(s -> sb.append(s.getStepOrder()).append(". ")
                        .append(prettyRole(s.getApproverRole().getName())).append('\n'));
        return reply("APPROVAL_CHAIN", me, sb.toString().trim());
    }

    // ---------------------------------------------------------------- helpers

    private ChatResponse fallback(User me, String text) {
        auditService.record("CHATBOT", me.getId(), AuditAction.CHATBOT_UNANSWERED,
                text.length() > 300 ? text.substring(0, 300) : text);
        return reply("UNKNOWN", me, "I'm not sure about that yet. I can explain how requisitions, approvals and "
                + "purchase orders work, check the status of a requisition or purchase order number, and show "
                + "what is waiting for your approval. For anything else, please contact the procurement team.");
    }

    private ChatResponse notVisible(String intent, User me, String number) {
        return reply(intent, me, "I could not find " + number + " among the records you are allowed to see. "
                + "Please check the number, or ask the requester or procurement.");
    }

    private ChatResponse reply(String intent, User me, String text) {
        return new ChatResponse(text, intent, starterSuggestions(me.getRole().getName()));
    }

    private List<String> starterSuggestions(String role) {
        return switch (role) {
            case "MANAGER", "DEPARTMENT_HEAD", "FINANCE_HEAD" -> List.of(
                    "What is waiting for my approval?", "What approvals does 80,000 need?",
                    "How does the approval process work?", "What does RETURNED mean?");
            case "PROCUREMENT_OFFICER" -> List.of(
                    "How does a purchase order work?", "How do I record received goods?",
                    "What approvals does 150000 need?", "What reports can I download?");
            case "ADMIN" -> List.of(
                    "What reports can I download?", "How does the budget check work?",
                    "How does the approval process work?", "What does CONVERTED mean?");
            default -> List.of(
                    "How do I create a requisition?", "Show my requisitions",
                    "What approvals does 50000 need?", "What does RETURNED mean?");
        };
    }

    private Optional<BigDecimal> findAmount(String text) {
        String cleaned = REQUISITION_NO.matcher(PURCHASE_ORDER_NO.matcher(text).replaceAll(" ")).replaceAll(" ");
        Matcher m = AMOUNT.matcher(cleaned);
        while (m.find()) {
            try {
                BigDecimal value = new BigDecimal(m.group(1).replace(",", ""));
                String unit = m.group(2) == null ? "" : m.group(2).toLowerCase(Locale.ROOT);
                if (unit.equals("k")) {
                    value = value.multiply(BigDecimal.valueOf(1_000));
                } else if (unit.startsWith("lakh") || unit.startsWith("lac")) {
                    value = value.multiply(BigDecimal.valueOf(100_000));
                } else if (unit.startsWith("crore")) {
                    value = value.multiply(BigDecimal.valueOf(10_000_000));
                }
                if (value.signum() > 0) {
                    return Optional.of(value);
                }
            } catch (NumberFormatException ignored) {
                // not a usable number, keep looking
            }
        }
        return Optional.empty();
    }

    private boolean containsAny(String text, String... phrases) {
        for (String phrase : phrases) {
            if (text.contains(phrase)) {
                return true;
            }
        }
        return false;
    }

    private String money(BigDecimal value) {
        return String.format(Locale.ENGLISH, "%,.2f", value);
    }

    private String firstName(User me) {
        String name = me.getFullName();
        int space = name.indexOf(' ');
        return space > 0 ? name.substring(0, space) : name;
    }

    private String prettyRole(String role) {
        StringBuilder sb = new StringBuilder();
        for (String part : role.toLowerCase(Locale.ROOT).split("_")) {
            if (!part.isEmpty()) {
                sb.append(Character.toUpperCase(part.charAt(0))).append(part.substring(1)).append(' ');
            }
        }
        return sb.toString().trim();
    }
}
