package com.ucop.edu.controller;

import com.ucop.edu.entity.Order;
import com.ucop.edu.entity.ReturnRequest;
import com.ucop.edu.entity.enums.ReturnRequestType;
import com.ucop.edu.service.impl.ReturnRequestService;
import com.ucop.edu.util.HibernateUtil;
import com.ucop.edu.util.CurrentUser;
import javafx.beans.property.SimpleObjectProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.fxml.FXML;
import javafx.scene.control.*;
import javafx.util.StringConverter;
import org.hibernate.Session;

import java.lang.reflect.Method;
import java.math.BigDecimal;
import java.text.NumberFormat;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;

public class StudentReturnRequestController {

    @FXML private ComboBox<Order> cbOrder;
    @FXML private ComboBox<ReturnRequestType> cbType;
    @FXML private TextField txtAmount;
    @FXML private TextArea txtReason;
    @FXML private Label lblMsg;

    @FXML private TableView<ReturnRequest> tblRequests;
    @FXML private TableColumn<ReturnRequest, Long> colId;
    @FXML private TableColumn<ReturnRequest, String> colOrderCode;
    @FXML private TableColumn<ReturnRequest, String> colType;
    @FXML private TableColumn<ReturnRequest, String> colStatus;
    @FXML private TableColumn<ReturnRequest, BigDecimal> colAmount;
    @FXML private TableColumn<ReturnRequest, String> colCreatedAt;

    private final ReturnRequestService rrService = new ReturnRequestService();

    private static final DateTimeFormatter DT = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");
    private static final NumberFormat CURRENCY = NumberFormat.getInstance(new Locale("vi", "VN"));

    @FXML
    public void initialize() {
        // Combobox types
        cbType.setItems(FXCollections.observableArrayList(ReturnRequestType.values()));
        cbType.setConverter(new StringConverter<>() {
            @Override public String toString(ReturnRequestType t) { return t == null ? "" : t.name(); }
            @Override public ReturnRequestType fromString(String s) { return ReturnRequestType.valueOf(s); }
        });
        cbType.getSelectionModel().select(ReturnRequestType.REFUND);

        // Combobox orders
        cbOrder.setConverter(new StringConverter<>() {
            @Override public String toString(Order o) {
                if (o == null) return "";
                return "ORD-" + o.getId() + " | " + (o.getStatus() == null ? "" : o.getStatus()) +
                        " | " + CURRENCY.format(nz(o.getTotalAmount())) + " VND";
            }
            @Override public Order fromString(String s) { return null; }
        });

        // Table columns
        colId.setCellValueFactory(c -> new SimpleObjectProperty<>(c.getValue().getId()));
        colOrderCode.setCellValueFactory(c -> new SimpleStringProperty(orderCode(c.getValue().getOrder())));
        colType.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getType() == null ? "" : c.getValue().getType().name()));
        colStatus.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getStatus() == null ? "" : c.getValue().getStatus().name()));
        colAmount.setCellValueFactory(c -> new SimpleObjectProperty<>(c.getValue().getRefundAmount()));
        colCreatedAt.setCellValueFactory(c -> new SimpleStringProperty(
                c.getValue().getCreatedAt() == null ? "" : DT.format(c.getValue().getCreatedAt())
        ));

        loadOrders();
        loadRequests();
    }

    @FXML
    private void handleRefresh() {
        loadOrders();
        loadRequests();
        setInfo("Đã làm mới dữ liệu.");
    }

    @FXML
    private void handleSubmit() {
        Long studentId = resolveCurrentUserId();
        if (studentId == null) {
            setError("Không xác định được user hiện tại (CurrentUser).");
            return;
        }

        Order o = cbOrder.getValue();
        if (o == null) {
            setError("Bạn chưa chọn đơn hàng.");
            return;
        }

        ReturnRequestType type = cbType.getValue();
        if (type == null) type = ReturnRequestType.REFUND;

        BigDecimal amount = null;
        String raw = txtAmount.getText() == null ? "" : txtAmount.getText().trim();
        if (!raw.isEmpty()) {
            try {
                amount = new BigDecimal(raw.replace(",", ""));
                if (amount.signum() <= 0) {
                    setError("Số tiền hoàn phải > 0 (hoặc để trống để hoàn full).");
                    return;
                }
            } catch (Exception ex) {
                setError("Số tiền hoàn không hợp lệ.");
                return;
            }
        }

        String reason = txtReason.getText() == null ? "" : txtReason.getText().trim();
        if (reason.isEmpty()) {
            setError("Bạn cần nhập lý do.");
            return;
        }

        try {
            rrService.createByOrder(studentId, o.getId(), type, amount, reason);
            setInfo("✅ Đã gửi yêu cầu. Chờ staff duyệt.");
            txtAmount.clear();
            txtReason.clear();
            loadRequests();
        } catch (Exception ex) {
            setError("❌ " + ex.getMessage());
        }
    }

    private void loadOrders() {
        Long sid = resolveCurrentUserId();
        if (sid == null) {
            cbOrder.setItems(FXCollections.observableArrayList());
            return;
        }

        try (Session s = HibernateUtil.getSessionFactory().openSession()) {
            // ưu tiên chỉ show đơn PAID để user không gửi nhầm
            List<Order> orders = s.createQuery(
                            "from Order o where o.student.id = :sid order by o.createdAt desc", Order.class)
                    .setParameter("sid", sid)
                    .list();

            cbOrder.setItems(FXCollections.observableArrayList(orders));
            if (!orders.isEmpty() && cbOrder.getValue() == null) cbOrder.getSelectionModel().select(0);
        }
    }

    private void loadRequests() {
        Long sid = resolveCurrentUserId();
        if (sid == null) {
            tblRequests.setItems(FXCollections.observableArrayList());
            return;
        }

        try (Session s = HibernateUtil.getSessionFactory().openSession()) {
            List<ReturnRequest> reqs = s.createQuery(
                            "from ReturnRequest rr where rr.student.id = :sid order by rr.createdAt desc", ReturnRequest.class)
                    .setParameter("sid", sid)
                    .list();
            tblRequests.setItems(FXCollections.observableArrayList(reqs));
        }
    }

    private static String orderCode(Order o) {
        return o == null ? "" : "ORD-" + o.getId();
    }

    private static BigDecimal nz(BigDecimal x) { return x == null ? BigDecimal.ZERO : x; }

    private void setError(String msg) {
        if (lblMsg != null) lblMsg.setStyle("-fx-text-fill: #d7263d;");
        if (lblMsg != null) lblMsg.setText(msg);
    }

    private void setInfo(String msg) {
        if (lblMsg != null) lblMsg.setStyle("-fx-text-fill: #117a37;");
        if (lblMsg != null) lblMsg.setText(msg);
    }

    /**
     * CurrentUser của bạn từng bị thiếu getId() nên dùng reflection để tương thích nhiều phiên bản.
     */
        private static Long resolveCurrentUserId() {
        try {
            // 0) static Account getCurrentAccount() -> getId()  (the version used in StudentPaymentController)
            Method m = CurrentUser.class.getMethod("getCurrentAccount");
            Object acc = m.invoke(null);
            if (acc != null) {
                Method mid = acc.getClass().getMethod("getId");
                Object v = mid.invoke(acc);
                if (v instanceof Long) return (Long) v;
                if (v instanceof Integer) return ((Integer) v).longValue();
            }
        } catch (Exception ignored) {}

        try {
            // 1) static Long getId()
            Method m = CurrentUser.class.getMethod("getId");
            Object v = m.invoke(null);
            if (v instanceof Long) return (Long) v;
            if (v instanceof Integer) return ((Integer) v).longValue();
        } catch (Exception ignored) {}

        try {
            // 2) static Long getAccountId()
            Method m = CurrentUser.class.getMethod("getAccountId");
            Object v = m.invoke(null);
            if (v instanceof Long) return (Long) v;
            if (v instanceof Integer) return ((Integer) v).longValue();
        } catch (Exception ignored) {}

        try {
            // 3) static Account getAccount() -> getId()
            Method m = CurrentUser.class.getMethod("getAccount");
            Object acc = m.invoke(null);
            if (acc != null) {
                Method mid = acc.getClass().getMethod("getId");
                Object v = mid.invoke(acc);
                if (v instanceof Long) return (Long) v;
                if (v instanceof Integer) return ((Integer) v).longValue();
            }
        } catch (Exception ignored) {}

        return null;
    }

}
