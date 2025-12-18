package com.ucop.edu.entity.enums;

/**
 * Payment trạng thái theo flow:
 * - PENDING: student đã "tạo thanh toán" (chờ staff xác nhận)
 * - PAID: staff đã xác nhận
 * - REJECTED: staff từ chối (sai thông tin / không nhận được tiền)
 */
public enum PaymentStatus {
    PENDING,
    PAID,
    REJECTED
}
