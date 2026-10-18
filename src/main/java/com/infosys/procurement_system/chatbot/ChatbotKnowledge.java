package com.infosys.procurement_system.chatbot;

import java.util.List;
import java.util.Optional;

/** Fixed answers about how procurement works in this application. Matched by keywords in the question. */
final class ChatbotKnowledge {

    record Faq(String topic, List<String> keywords, String answer) {
    }

    private static final List<Faq> FAQS = List.of(
            new Faq("CREATE_REQUISITION",
                    List.of("create requisition", "raise requisition", "new requisition", "create a requisition",
                            "raise a requisition", "make a requisition", "purchase request",
                            "request to buy", "how do i buy", "how to buy", "want to buy", "need to buy", "raise a request"),
                    """
                    To raise a purchase requisition:
                    1. Open Requisitions and choose New requisition.
                    2. Enter a title, a priority and, if you know it, the date you need the goods.
                    3. Add one or more items: category, name, quantity, unit and estimated unit price.
                    4. Save it. It stays as a DRAFT and you can still edit it.
                    5. Submit it with a short justification. The system picks the approval workflow from the total amount."""),
            new Faq("SUBMIT",
                    List.of("submit", "send for approval", "send it for approval"),
                    """
                    Submitting turns a DRAFT (or a RETURNED requisition) into PENDING_APPROVAL. You must add at least one item, \
                    a total above zero and a justification. The system also checks your department's annual budget: if the total \
                    committed spend plus this request would exceed the budget, the submission is refused."""),
            new Faq("APPROVAL_PROCESS",
                    List.of("approval process", "how does approval", "approval work", "approval levels", "approval chain",
                            "who approves", "who can approve", "how many approvals", "approval flow"),
                    """
                    Every submitted requisition follows an approval chain chosen by its total amount (low, medium or high value). \
                    Each step needs a specific role, one step at a time. An approver can approve, reject or return it. \
                    Reject and return need a comment. You cannot approve your own requisition. Ask me, for example, \
                    "What approvals does 80,000 need?" to see the exact chain."""),
            new Faq("STATUSES",
                    List.of("status mean", "statuses", "what does draft", "what is draft", "what does returned",
                            "what is returned", "pending_approval", "converted"),
                    """
                    Requisition statuses:
                    - DRAFT: being prepared, only you can edit it.
                    - PENDING_APPROVAL: waiting for an approver.
                    - APPROVED: fully approved, procurement can create a purchase order.
                    - RETURNED: sent back for changes; edit it and submit again.
                    - REJECTED: declined; it cannot be reopened.
                    - CANCELLED: withdrawn.
                    - CONVERTED: a purchase order has been created from it."""),
            new Faq("RETURNED",
                    List.of("returned", "sent back", "send back", "resubmit"),
                    """
                    A RETURNED requisition was sent back by an approver, with a comment explaining why. Open it, make the \
                    changes, and submit it again. It starts a new approval round from the first step."""),
            new Faq("CANCEL",
                    List.of("cancel", "withdraw"),
                    """
                    The requester can cancel a requisition that is a DRAFT, PENDING_APPROVAL or RETURNED, with a reason. \
                    Any waiting approvals are cancelled too. Approved or converted requisitions cannot be cancelled here."""),
            new Faq("PURCHASE_ORDER",
                    List.of("purchase order", "how does po", "po process", "create po", "create a po", "make a po"),
                    """
                    Purchase orders are created by a procurement officer from an APPROVED requisition, for an active, compliant \
                    supplier that is registered for the item categories. The lifecycle is: CREATED, ISSUED, CONFIRMED by the \
                    supplier, then PARTIALLY_RECEIVED or RECEIVED as goods arrive, and finally CLOSED. A PO can be cancelled \
                    before any goods are received, which makes the requisition APPROVED again."""),
            new Faq("RECEIVING",
                    List.of("receive goods", "goods received", "received goods", "record goods", "record received",
                            "receiving", "delivery", "delivered", "partial delivery"),
                    """
                    When goods arrive, the procurement officer records the quantity received for each PO item. \
                    You can receive in several deliveries, but never more than ordered. Once everything has arrived the PO \
                    becomes RECEIVED and can then be closed."""),
            new Faq("BUDGET",
                    List.of("budget", "spending limit", "spend limit"),
                    """
                    Each department has an annual budget. When a requisition is submitted, the system adds the money already \
                    committed this year (pending, approved and converted requisitions) to the new total. If that is more \
                    than the department budget, the submission is refused. Finance and management can see spend against \
                    budget in the analytics dashboard."""),
            new Faq("SUPPLIERS",
                    List.of("supplier", "vendor"),
                    """
                    Suppliers are registered and managed by procurement. A supplier must be ACTIVE and not NON_COMPLIANT, and \
                    registered for the right categories, before it can receive a purchase order. For privacy I cannot show \
                    supplier details in chat; procurement can help you with a specific supplier."""),
            new Faq("REPORTS",
                    List.of("report", "download", "excel", "pdf", "export"),
                    """
                    Managers, department heads, finance, procurement and admin can download reports as PDF or Excel: spend by \
                    department, category and supplier, monthly spend, approver performance, requisitions and purchase orders. \
                    You will find them on the Reports page."""),
            new Faq("ACCESS",
                    List.of("password", "login", "log in", "forgot", "account locked", "cannot sign in", "can't sign in"),
                    """
                    Sign in with your work email and password. If you forgot your password or cannot sign in, please contact \
                    an administrator; I cannot reset passwords or see account details."""));

    private ChatbotKnowledge() {
    }

    /** The FAQ with the most keyword hits, if any keyword appears in the (lower-case) text. */
    static Optional<Faq> find(String lowerCaseText) {
        Faq best = null;
        int bestScore = 0;
        for (Faq faq : FAQS) {
            int score = 0;
            for (String keyword : faq.keywords()) {
                if (lowerCaseText.contains(keyword)) {
                    score++;
                }
            }
            if (score > bestScore) {
                best = faq;
                bestScore = score;
            }
        }
        return Optional.ofNullable(best);
    }
}
