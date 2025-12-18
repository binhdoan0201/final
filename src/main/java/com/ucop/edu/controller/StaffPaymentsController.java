package com.ucop.edu.controller;

import com.ucop.edu.entity.Payment;
import com.ucop.edu.service.impl.PaymentService;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.fxml.FXML;
import javafx.scene.control.*;
import javafx.stage.Stage;

import java.math.BigDecimal;
import java.text.NumberFormat;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;

public class StaffPaymentsController {

    @FXML private TableView<Payment> tbl;
    @FXML private TableColumn<Payment, String> colId;
    @FXML private TableColumn<Payment, String> colOrder;
    @FXML private TableColumn<Payment, String> colStudent;
    @FXML private TableColumn<Payment, String> colMethod;
    @FXML private TableColumn<Payment, String> colAmount;
    @FXML private TableColumn<Payment, String> colPaidAt;
    @FXML private TableColumn<Payment, String> colStatus;

    @FXML private TextArea txtNote;
    @FXML private Label lblMsg;

    private final PaymentService service = new PaymentService();
    private final ObservableList<Payment> data = FXCollections.observableArrayList();

    private final NumberFormat vnd = NumberFormat.getCurrencyInstance(new Locale("vi", "VN"));
    private final DateTimeFormatter dtf = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    @FXML
    public void initialize() {
        colId.setCellValueFactory(c -> new SimpleStringProperty(String.valueOf(c.getValue().getId())));
        colOrder.setCellValueFactory(c -> new SimpleStringProperty("#Order " + safeOrderId(c.getValue())));
        colStudent.setCellValueFactory(c -> new SimpleStringProperty(safeStudentUsername(c.getValue())));
        colMethod.setCellValueFactory(c ->
        new SimpleStringProperty(
            c.getValue().getPaymentMethod() == null
                ? ""
                : c.getValue().getPaymentMethod().name()
        )
    );
        colAmount.setCellValueFactory(c -> new SimpleStringProperty(vnd.format(safeAmount(c.getValue().getAmount()))));
        colPaidAt.setCellValueFactory(c -> new SimpleStringProperty(
                c.getValue().getPaidAt() == null ? "-" : dtf.format(c.getValue().getPaidAt())
        ));
        colStatus.setCellValueFactory(c -> new SimpleStringProperty(String.valueOf(c.getValue().getStatus())));

        tbl.setItems(data);
        reload();
    }

    private Long safeOrderId(Payment p) {
        try {
            return p.getOrder() == null ? null : p.getOrder().getId();
        } catch (Exception e) {
            return null;
        }
    }

    private String safeStudentUsername(Payment p) {
        try {
            if (p.getOrder() != null && p.getOrder().getStudent() != null) {
                return p.getOrder().getStudent().getUsername();
            }
        } catch (Exception ignored) {}
        return "";
    }

    private BigDecimal safeAmount(BigDecimal a) {
        return a == null ? BigDecimal.ZERO : a;
    }

    @FXML
    public void reload() {
        try {
            List<Payment> pending = service.listPending();
            data.setAll(pending);
            lblMsg.setText("Đang có " + pending.size() + " thanh toán chờ duyệt.");
        } catch (Exception e) {
            lblMsg.setText("Lỗi tải danh sách: " + e.getMessage());
        }
    }

    @FXML
    public void confirm() {
        Payment sel = tbl.getSelectionModel().getSelectedItem();
        if (sel == null) { lblMsg.setText("Hãy chọn 1 dòng để xác nhận."); return; }

        try {
            service.confirmPayment(sel.getId(), safe(txtNote.getText()));
            lblMsg.setText("Đã xác nhận thanh toán #" + sel.getId());
            reload();
        } catch (Exception e) {
            lblMsg.setText("Lỗi xác nhận: " + e.getMessage());
        }
    }

    @FXML
    public void reject() {
        Payment sel = tbl.getSelectionModel().getSelectedItem();
        if (sel == null) { lblMsg.setText("Hãy chọn 1 dòng để từ chối."); return; }

        try {
            service.rejectPayment(sel.getId(), safe(txtNote.getText()));
            lblMsg.setText("Đã từ chối thanh toán #" + sel.getId());
            reload();
        } catch (Exception e) {
            lblMsg.setText("Lỗi từ chối: " + e.getMessage());
        }
    }

    @FXML
    public void back() {
        Stage st = (Stage) tbl.getScene().getWindow();
        st.close(); // quay lại màn trước (staff dashboard)
    }

    private String safe(String s) {
        return s == null ? "" : s.trim();
    }
}
