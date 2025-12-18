package com.ucop.edu.controller;

import com.ucop.edu.entity.ReturnRequest;
import com.ucop.edu.service.impl.ReturnRequestService;
import javafx.beans.property.SimpleObjectProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.scene.Node;
import javafx.scene.control.*;
import javafx.stage.Stage;

import java.math.BigDecimal;
import java.text.NumberFormat;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;

/**
 * Staff xử lý ReturnRequest:
 * - Approve: đổi status -> APPROVED (có thể set số tiền duyệt + ghi chú)
 * - Reject: đổi status -> REJECTED
 * - ProcessToWallet: cộng tiền vào ví và ghi lịch sử (thường dựa trên số tiền đã duyệt)
 */
public class StaffReturnRequestController {

    @FXML private TableView<ReturnRequest> tblRequests;
    @FXML private TableColumn<ReturnRequest, Long> colId;
    @FXML private TableColumn<ReturnRequest, String> colOrderCode;
    @FXML private TableColumn<ReturnRequest, String> colStudent;
    @FXML private TableColumn<ReturnRequest, String> colType;
    @FXML private TableColumn<ReturnRequest, String> colStatus;
    @FXML private TableColumn<ReturnRequest, BigDecimal> colAmount;
    @FXML private TableColumn<ReturnRequest, String> colReason;

    @FXML private TableColumn<ReturnRequest, String> colCreatedAt;

    @FXML private TextField txtApproveAmount;
    @FXML private TextField txtNote;
    @FXML private Label lblMsg;

    private final ReturnRequestService service = new ReturnRequestService();
    private final DateTimeFormatter dtf = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    @FXML
    public void initialize() {
        // set resize policy trong code để tránh lỗi FXML coercion
        if (tblRequests != null) {
            tblRequests.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY);
        }

        if (colId != null) colId.setCellValueFactory(c -> new SimpleObjectProperty<>(c.getValue().getId()));

        // “Mã đơn”: lấy EnrollmentId (an toàn, không phụ thuộc sâu vào quan hệ Order)
        if (colOrderCode != null) colOrderCode.setCellValueFactory(c -> {
            try {
                if (c.getValue().getEnrollment() == null) return new SimpleStringProperty("");
                Long id = c.getValue().getEnrollment().getId();
                return new SimpleStringProperty(id == null ? "" : String.valueOf(id));
            } catch (Exception ex) {
                return new SimpleStringProperty("");
            }
        });

        if (colStudent != null) colStudent.setCellValueFactory(c -> {
            try {
                if (c.getValue().getStudent() == null) return new SimpleStringProperty("");
                String u = c.getValue().getStudent().getUsername();
                return new SimpleStringProperty(u == null ? "" : u);
            } catch (Exception ex) {
                return new SimpleStringProperty("");
            }
        });

        if (colType != null) colType.setCellValueFactory(c ->
                new SimpleStringProperty(c.getValue().getType() == null ? "" : c.getValue().getType().name()));

        if (colStatus != null) colStatus.setCellValueFactory(c ->
                new SimpleStringProperty(c.getValue().getStatus() == null ? "" : c.getValue().getStatus().name()));

        if (colAmount != null) {
            colAmount.setCellValueFactory(c -> new SimpleObjectProperty<>(c.getValue().getRefundAmount()));
            colAmount.setCellFactory(tc -> new TableCell<>() {
                @Override protected void updateItem(BigDecimal item, boolean empty) {
                    super.updateItem(item, empty);
                    if (empty || item == null) { setText(""); return; }
                    setText(NumberFormat.getCurrencyInstance(new Locale("vi", "VN")).format(item));
                }
            });
        }

        if (colCreatedAt != null) colCreatedAt.setCellValueFactory(c -> {
            String s = (c.getValue().getCreatedAt() == null) ? "" : dtf.format(c.getValue().getCreatedAt());
            return new SimpleStringProperty(s);
        });

        reload(null);
    }

    @FXML
    public void reload(ActionEvent e) {
        try {
            List<ReturnRequest> list = service.listRequested();
            tblRequests.getItems().setAll(list);
            lblMsg.setText("Đã tải " + list.size() + " yêu cầu.");
        } catch (Exception ex) {
            lblMsg.setText("Lỗi tải dữ liệu: " + ex.getMessage());
        }
    }

    @FXML
    public void approve(ActionEvent e) {
        ReturnRequest rr = tblRequests.getSelectionModel().getSelectedItem();
        if (rr == null) { lblMsg.setText("Chọn 1 yêu cầu để duyệt."); return; }
        try {
            BigDecimal amount = parseMoneyOrNull(txtApproveAmount.getText());
            service.approve(rr.getId(), amount, txtNote.getText());
            lblMsg.setText("✅ Đã duyệt yêu cầu #" + rr.getId());
            reload(null);
        } catch (Exception ex) {
            lblMsg.setText("Duyệt lỗi: " + ex.getMessage());
        }
    }

    @FXML
    public void reject(ActionEvent e) {
        ReturnRequest rr = tblRequests.getSelectionModel().getSelectedItem();
        if (rr == null) { lblMsg.setText("Chọn 1 yêu cầu để từ chối."); return; }
        try {
            service.reject(rr.getId(), txtNote.getText());
            lblMsg.setText("⛔ Đã từ chối yêu cầu #" + rr.getId());
            reload(null);
        } catch (Exception ex) {
            lblMsg.setText("Từ chối lỗi: " + ex.getMessage());
        }
    }

    @FXML
    public void processToWallet(ActionEvent e) {
        ReturnRequest rr = tblRequests.getSelectionModel().getSelectedItem();
        if (rr == null) { lblMsg.setText("Chọn 1 yêu cầu để hoàn tiền vào ví."); return; }
        try {
            // service hiện tại dùng chữ ký: processToWallet(Long requestId)
            // Số tiền hoàn sẽ dựa trên số tiền đã duyệt / thông tin trong ticket
            service.processToWallet(rr.getId());
            lblMsg.setText("💰 Đã hoàn tiền vào ví cho yêu cầu #" + rr.getId());
            reload(null);
        } catch (Exception ex) {
            lblMsg.setText("Hoàn tiền lỗi: " + ex.getMessage());
        }
    }

    @FXML
    public void back(ActionEvent e) {
        Stage st = (Stage) ((Node) e.getSource()).getScene().getWindow();
        st.close();
    }

    private BigDecimal parseMoneyOrNull(String s) {
        if (s == null) return null;
        s = s.trim();
        if (s.isEmpty()) return null;
        s = s.replace(".", "").replace(",", "");
        return new BigDecimal(s);
    }
}
