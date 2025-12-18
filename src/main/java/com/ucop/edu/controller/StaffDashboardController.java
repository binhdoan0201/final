package com.ucop.edu.controller;

import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.stage.Stage;

/**
 * Staff dashboard:
 * - Duyệt thanh toán (Payment PENDING -> PAID)
 * - Duyệt hoàn tiền / hoàn đổi
 * - Đăng xuất
 */
public class StaffDashboardController {

    @FXML
    public void openPaymentApprovals(ActionEvent e) {
        // Trong project của bạn đang có file: /fxml/payment_management.fxml
        openWindow("/fxml/staff-payments.fxml", "Duyệt thanh toán");
    }

    @FXML
    public void openReturnRequests(ActionEvent e) {
        openWindow("/fxml/staff-return-requests.fxml", "Duyệt yêu cầu hoàn tiền / hoàn đổi");
    }

    @FXML
    public void handleLogout(ActionEvent e) {
        // Mở login và đóng cửa sổ hiện tại
        try {
            Parent root = FXMLLoader.load(getClass().getResource("/fxml/login.fxml"));
            Stage loginStage = new Stage();
            loginStage.setTitle("Đăng nhập");
            loginStage.setScene(new Scene(root));
            loginStage.show();

            Stage current = (Stage) ((Node) e.getSource()).getScene().getWindow();
            current.close();
        } catch (Exception ex) {
            ex.printStackTrace();
        }
    }

    private void openWindow(String fxmlPath, String title) {
        try {
            Parent root = FXMLLoader.load(getClass().getResource(fxmlPath));
            Stage st = new Stage();
            st.setTitle(title);
            st.setScene(new Scene(root));
            st.show();
        } catch (Exception ex) {
            ex.printStackTrace();
        }
    }
}
