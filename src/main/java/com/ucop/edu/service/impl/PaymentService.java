package com.ucop.edu.service.impl;

import com.ucop.edu.entity.Enrollment;
import com.ucop.edu.entity.Order;
import com.ucop.edu.entity.Payment;
import com.ucop.edu.entity.enums.EnrollmentStatus;
import com.ucop.edu.entity.enums.PaymentMethod;
import com.ucop.edu.entity.enums.PaymentStatus;
import com.ucop.edu.repository.PaymentRepository;
import com.ucop.edu.util.HibernateUtil;
import org.hibernate.Session;
import org.hibernate.Transaction;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Flow:
 * - Student tạo thanh toán -> Payment.PENDING, Order.status = PENDING_PAYMENT, Enrollment.status = PENDING_PAYMENT
 * - Staff xác nhận -> Payment.PAID, Order.status = PAID, Enrollment.status = PAID + update paidAmount
 * - Staff từ chối -> Payment.REJECTED, Order.status = PAYMENT_REJECTED
 */
public class PaymentService {

    private final PaymentRepository repo = new PaymentRepository();

    /**
     * Wrapper để StudentPaymentController gọi (giữ đúng signature).
     * Tạo Payment ở trạng thái PENDING.
     */
    public Payment payOrder(Long studentId,
                            Long orderId,
                            BigDecimal amountOrNull,
                            PaymentMethod method,
                            String transactionIdOrNull) {
        return createPendingPayment(studentId, orderId, method, amountOrNull, transactionIdOrNull);
    }

    // ===== STUDENT: tạo payment ở trạng thái PENDING =====
    public Payment createPendingPayment(Long studentId,
                                        Long orderId,
                                        PaymentMethod method,
                                        BigDecimal amountOrNull,
                                        String transactionIdOrNull) {
        Transaction tx = null;

        try (Session s = HibernateUtil.getSessionFactory().openSession()) {
            tx = s.beginTransaction();

            Order o = s.get(Order.class, orderId);
            if (o == null) throw new IllegalStateException("Order không tồn tại");
            if (o.getStudent() == null || o.getStudent().getId() == null ||
                !o.getStudent().getId().equals(studentId)) {
                throw new IllegalStateException("Order không thuộc về bạn");
            }

            // chặn tạo payment lặp nếu order đã PAID
            if ("PAID".equalsIgnoreCase(o.getStatus())) {
                throw new IllegalStateException("Order đã PAID rồi");
            }

            BigDecimal amount = (amountOrNull != null) ? amountOrNull : nz(o.getTotalAmount());
            if (amount.signum() <= 0) throw new IllegalStateException("Số tiền thanh toán phải > 0");
            if (method == null) throw new IllegalStateException("Chưa chọn phương thức thanh toán");

            Payment p = new Payment();
            p.setOrder(o);
            p.setEnrollment(o.getEnrollment()); // bảng payments có enrollment_id
            p.setAmount(amount);
            p.setPaymentMethod(method);
            p.setStatus(PaymentStatus.PENDING);
            p.setTransactionId(transactionIdOrNull);

            // nếu entity Payment có createdAt/paidAt thì set để UI không null
            try { p.setCreatedAt(LocalDateTime.now()); } catch (Exception ignored) {}

            s.persist(p);

            // ✅ trạng thái order theo yêu cầu: PENDING_PAYMENT
            o.setStatus("PENDING_PAYMENT");
            s.merge(o);

            // ✅ nếu có enrollment thì set sang PENDING_PAYMENT (enum)
            Enrollment e = o.getEnrollment();
            if (e != null) {
                if (e.getStatus() == null || e.getStatus() == EnrollmentStatus.PLACED || e.getStatus() == EnrollmentStatus.CART) {
                    e.setStatus(EnrollmentStatus.PENDING_PAYMENT);
                }
                s.merge(e);
            }

            tx.commit();
            return p;
        } catch (Exception ex) {
            if (tx != null) tx.rollback();
            throw new RuntimeException("Tạo payment PENDING thất bại: " + ex.getMessage(), ex);
        }
    }

    // ===== STAFF: list payment đang chờ xác nhận =====
    public List<Payment> listPending() {
        try (Session s = HibernateUtil.getSessionFactory().openSession()) {
            return repo.findByStatusFetchUI(s, PaymentStatus.PENDING);
        }
    }

    // ===== STAFF: confirm payment => PAID =====
    public void confirmPayment(Long paymentId, String staffNoteOrNull) {
        Transaction tx = null;

        try (Session s = HibernateUtil.getSessionFactory().openSession()) {
            tx = s.beginTransaction();

            Payment p = repo.findByIdFetchUI(s, paymentId);
            if (p == null) throw new IllegalStateException("Payment không tồn tại");
            if (p.getStatus() != PaymentStatus.PENDING)
                throw new IllegalStateException("Chỉ confirm khi Payment ở PENDING");

            p.setStatus(PaymentStatus.PAID);
            p.setPaidAt(LocalDateTime.now());

            Order o = p.getOrder();
            if (o != null) {
                o.setStatus("PAID");
                s.merge(o);
            }

            // ✅ cập nhật enrollment.paid_amount + status enum
            Enrollment e = p.getEnrollment();
            if (e == null && o != null) e = o.getEnrollment();

            if (e != null) {
                BigDecimal paid = nz(e.getPaidAmount());
                e.setPaidAmount(paid.add(nz(p.getAmount())));

                // set status sang PAID nếu đang PENDING_PAYMENT/PLACED
                if (e.getStatus() == null || e.getStatus() == EnrollmentStatus.PENDING_PAYMENT || e.getStatus() == EnrollmentStatus.PLACED) {
                    e.setStatus(EnrollmentStatus.PAID);
                }
                s.merge(e);
            }

            s.merge(p);
            tx.commit();
        } catch (Exception ex) {
            if (tx != null) tx.rollback();
            throw new RuntimeException("Confirm payment thất bại: " + ex.getMessage(), ex);
        }
    }

    // ===== STAFF: reject payment =====
    public void rejectPayment(Long paymentId, String staffNoteOrNull) {
        Transaction tx = null;

        try (Session s = HibernateUtil.getSessionFactory().openSession()) {
            tx = s.beginTransaction();

            Payment p = repo.findByIdFetchUI(s, paymentId);
            if (p == null) throw new IllegalStateException("Payment không tồn tại");
            if (p.getStatus() != PaymentStatus.PENDING)
                throw new IllegalStateException("Chỉ reject khi Payment ở PENDING");

            p.setStatus(PaymentStatus.REJECTED);

            Order o = p.getOrder();
            if (o != null) {
                o.setStatus("PAYMENT_REJECTED");
                s.merge(o);
            }

            s.merge(p);
            tx.commit();
        } catch (Exception ex) {
            if (tx != null) tx.rollback();
            throw new RuntimeException("Reject payment thất bại: " + ex.getMessage(), ex);
        }
    }

    private static BigDecimal nz(BigDecimal x) {
        return x == null ? BigDecimal.ZERO : x;
    }
}
