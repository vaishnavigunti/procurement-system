package com.infosys.procurement_system.purchaseorder;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.infosys.procurement_system.TestData;
import com.infosys.procurement_system.audit.AuditService;
import com.infosys.procurement_system.category.Category;
import com.infosys.procurement_system.common.CurrentUserProvider;
import com.infosys.procurement_system.common.exception.BadRequestException;
import com.infosys.procurement_system.common.exception.ConflictException;
import com.infosys.procurement_system.common.exception.ForbiddenOperationException;
import com.infosys.procurement_system.department.Department;
import com.infosys.procurement_system.requisition.Requisition;
import com.infosys.procurement_system.requisition.RequisitionItem;
import com.infosys.procurement_system.requisition.RequisitionRepository;
import com.infosys.procurement_system.requisition.RequisitionStatus;
import com.infosys.procurement_system.supplier.ComplianceStatus;
import com.infosys.procurement_system.supplier.Supplier;
import com.infosys.procurement_system.supplier.SupplierRepository;
import com.infosys.procurement_system.supplier.SupplierStatus;
import com.infosys.procurement_system.user.User;
import java.math.BigDecimal;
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

/** Who may create purchase orders, which suppliers are allowed, and how receiving goods works. */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class PurchaseOrderServiceTest {

    @Mock PurchaseOrderRepository purchaseOrderRepository;
    @Mock RequisitionRepository requisitionRepository;
    @Mock SupplierRepository supplierRepository;
    @Mock AuditService auditService;
    @Mock CurrentUserProvider currentUserProvider;
    @InjectMocks PurchaseOrderService service;

    User asha;
    User suresh;
    Category hardware;
    Requisition requisition;
    RequisitionItem laptopItem;
    Supplier supplier;

    @BeforeEach
    void setUp() {
        Department it = TestData.department(1, "Information Technology", "1000000");
        asha = TestData.user(1, "Asha Employee", TestData.role(1, "EMPLOYEE"), it);
        suresh = TestData.user(2, "Suresh Procurement", TestData.role(5, "PROCUREMENT_OFFICER"), it);
        hardware = TestData.category(1, "IT Hardware");

        requisition = TestData.requisition(5L, "PR-2026-00005", "Laptops", asha, RequisitionStatus.APPROVED, "80000.00");
        laptopItem = TestData.addItem(requisition, 1, hardware, "Laptop", 2, "40000");

        supplier = new Supplier();
        supplier.setId(3L);
        supplier.setName("TechSource");
        supplier.setStatus(SupplierStatus.ACTIVE);
        supplier.setComplianceStatus(ComplianceStatus.COMPLIANT);
        supplier.getCategories().add(hardware);

        when(currentUserProvider.requireCurrentUser()).thenReturn(suresh);
        when(requisitionRepository.findById(5L)).thenReturn(Optional.of(requisition));
        when(supplierRepository.findById(3L)).thenReturn(Optional.of(supplier));
        when(purchaseOrderRepository.nextPurchaseOrderNumber()).thenReturn(1L);
        when(purchaseOrderRepository.save(any(PurchaseOrder.class))).thenAnswer(call -> call.getArgument(0));
    }

    private PurchaseOrderRequest request() {
        return new PurchaseOrderRequest(5L, 3L, null, "Net 30", "Main office");
    }

    // ------------------------------------------------------------------ creating

    @Test
    void anApprovedRequisitionBecomesAPurchaseOrder() {
        PurchaseOrderResponse response = service.create(request());

        assertThat(response.status()).isEqualTo(PurchaseOrderStatus.CREATED);
        assertThat(response.poNumber()).startsWith("PO-").endsWith("-00001");
        assertThat(response.totalAmount()).isEqualByComparingTo("80000");
        assertThat(response.items()).hasSize(1);
        assertThat(response.items().get(0).orderedQuantity()).isEqualTo(2);
        assertThat(response.fulfillmentPercent()).isZero();
        assertThat(requisition.getStatus()).isEqualTo(RequisitionStatus.CONVERTED);
    }

    @Test
    void employeesCannotCreatePurchaseOrders() {
        when(currentUserProvider.requireCurrentUser()).thenReturn(asha);

        assertThatThrownBy(() -> service.create(request())).isInstanceOf(ForbiddenOperationException.class);
        verify(purchaseOrderRepository, never()).save(any());
    }

    @Test
    void onlyApprovedRequisitionsCanBeOrdered() {
        requisition.setStatus(RequisitionStatus.PENDING_APPROVAL);

        assertThatThrownBy(() -> service.create(request()))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("APPROVED");
    }

    @Test
    void aRequisitionCannotHaveTwoLiveOrders() {
        when(purchaseOrderRepository.existsByRequisitionIdAndStatusNot(anyLong(), any())).thenReturn(true);

        assertThatThrownBy(() -> service.create(request()))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("already has a purchase order");
    }

    @Test
    void aSupplierThatIsNotActiveIsRefused() {
        supplier.setStatus(SupplierStatus.SUSPENDED);

        assertThatThrownBy(() -> service.create(request())).isInstanceOf(ConflictException.class);
    }

    @Test
    void aNonCompliantSupplierIsRefused() {
        supplier.setComplianceStatus(ComplianceStatus.NON_COMPLIANT);

        assertThatThrownBy(() -> service.create(request()))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("NON_COMPLIANT");
    }

    @Test
    void aSupplierMustBeRegisteredForEveryItemCategory() {
        supplier.getCategories().clear();

        assertThatThrownBy(() -> service.create(request()))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("not registered for category");
    }

    // ------------------------------------------------------------------ lifecycle

    private PurchaseOrder order(PurchaseOrderStatus status, int ordered, int received) {
        PurchaseOrder po = new PurchaseOrder();
        po.setId(7L);
        po.setPoNumber("PO-2026-00001");
        po.setRequisition(requisition);
        po.setSupplier(supplier);
        po.setCreatedBy(suresh);
        po.setStatus(status);
        po.setTotalAmount(new BigDecimal("160000"));
        PurchaseOrderItem item = new PurchaseOrderItem();
        item.setId(11L);
        item.setPurchaseOrder(po);
        item.setRequisitionItem(laptopItem);
        item.setOrderedQuantity(ordered);
        item.setReceivedQuantity(received);
        item.setUnitPrice(new BigDecimal("40000"));
        po.getItems().add(item);
        when(purchaseOrderRepository.findById(7L)).thenReturn(Optional.of(po));
        return po;
    }

    private PurchaseOrderReceiveRequest received(int quantity) {
        return new PurchaseOrderReceiveRequest(List.of(new PurchaseOrderReceiveRequest.Line(11L, quantity)));
    }

    @Test
    void goodsCanArriveInSeveralDeliveries() {
        PurchaseOrder po = order(PurchaseOrderStatus.CONFIRMED, 4, 0);

        PurchaseOrderResponse partial = service.receive(7L, received(3));
        assertThat(partial.status()).isEqualTo(PurchaseOrderStatus.PARTIALLY_RECEIVED);
        assertThat(partial.fulfillmentPercent()).isEqualTo(75);

        PurchaseOrderResponse complete = service.receive(7L, received(1));
        assertThat(complete.status()).isEqualTo(PurchaseOrderStatus.RECEIVED);
        assertThat(complete.fulfillmentPercent()).isEqualTo(100);
        assertThat(po.getItems().get(0).getReceivedQuantity()).isEqualTo(4);
    }

    @Test
    void youCannotReceiveMoreThanWasOrdered() {
        PurchaseOrder po = order(PurchaseOrderStatus.CONFIRMED, 4, 3);

        assertThatThrownBy(() -> service.receive(7L, received(2)))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("only 1 still expected");
        assertThat(po.getItems().get(0).getReceivedQuantity()).isEqualTo(3);
        assertThat(po.getStatus()).isEqualTo(PurchaseOrderStatus.CONFIRMED);
    }

    @Test
    void goodsCannotBeReceivedBeforeTheSupplierConfirms() {
        order(PurchaseOrderStatus.ISSUED, 4, 0);

        assertThatThrownBy(() -> service.receive(7L, received(1))).isInstanceOf(ConflictException.class);
    }

    @Test
    void theStagesMustFollowEachOther() {
        order(PurchaseOrderStatus.CREATED, 4, 0);

        assertThatThrownBy(() -> service.close(7L, new PurchaseOrderCloseRequest("too early")))
                .isInstanceOf(ConflictException.class);
        assertThat(service.issue(7L).status()).isEqualTo(PurchaseOrderStatus.ISSUED);
    }

    @Test
    void closingNeedsAFullyReceivedOrder() {
        order(PurchaseOrderStatus.RECEIVED, 4, 4);

        assertThat(service.close(7L, new PurchaseOrderCloseRequest("All delivered")).status())
                .isEqualTo(PurchaseOrderStatus.CLOSED);
    }

    @Test
    void cancellingFreesTheRequisitionForANewOrder() {
        order(PurchaseOrderStatus.CONFIRMED, 4, 0);
        requisition.setStatus(RequisitionStatus.CONVERTED);

        PurchaseOrderResponse response = service.cancel(7L, new PurchaseOrderCancelRequest("Supplier out of stock"));

        assertThat(response.status()).isEqualTo(PurchaseOrderStatus.CANCELLED);
        assertThat(requisition.getStatus()).isEqualTo(RequisitionStatus.APPROVED);
    }

    @Test
    void anOrderThatReceivedGoodsCannotBeCancelled() {
        order(PurchaseOrderStatus.PARTIALLY_RECEIVED, 4, 1);

        assertThatThrownBy(() -> service.cancel(7L, new PurchaseOrderCancelRequest("changed my mind")))
                .isInstanceOf(ConflictException.class);
    }

    @Test
    void employeesCannotRunTheLifecycle() {
        order(PurchaseOrderStatus.CREATED, 4, 0);
        when(currentUserProvider.requireCurrentUser()).thenReturn(asha);

        assertThatThrownBy(() -> service.issue(7L)).isInstanceOf(ForbiddenOperationException.class);
    }
}
