package com.rently.service;

import com.razorpay.Order;
import com.razorpay.RazorpayClient;
import com.razorpay.Refund;
import com.razorpay.Utils;
import com.rently.dto.payment.CreateOrderRequest;
import com.rently.dto.payment.PaymentOrderResponse;
import com.rently.dto.payment.PaymentVerifyRequest;
import com.rently.exception.BusinessException;
import com.rently.exception.ForbiddenException;
import com.rently.exception.ResourceNotFoundException;
import com.rently.model.Booking;
import com.rently.model.Payment;
import com.rently.model.User;
import com.rently.model.enums.BookingStatus;
import com.rently.repository.BookingRepository;
import com.rently.repository.PaymentRepository;
import com.rently.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.json.JSONObject;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import jakarta.annotation.PostConstruct;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Optional;

@Slf4j
@Service
@RequiredArgsConstructor
public class PaymentService {

    private final PaymentRepository paymentRepository;
    private final BookingRepository bookingRepository;
    private final UserRepository userRepository;
    private final NotificationService notificationService;

    @Value("${razorpay.key-id:}")
    private String keyId;

    @Value("${razorpay.key-secret:}")
    private String keySecret;

    @Value("${razorpay.currency:INR}")
    private String currency;

    private RazorpayClient razorpayClient;

    @PostConstruct
    public void init() {
        if (keyId == null || keyId.isBlank() || keySecret == null || keySecret.isBlank()) {
            log.warn("Razorpay credentials not configured — payment gateway disabled");
            return;
        }
        try {
            this.razorpayClient = new RazorpayClient(keyId, keySecret);
        } catch (Exception e) {
            log.error("Failed to initialize Razorpay Client", e);
        }
    }

    @Transactional
    public PaymentOrderResponse createOrder(CreateOrderRequest req, String userEmail) {
        User user = userRepository.findByEmail(userEmail)
                .orElseThrow(() -> new BusinessException("User not found"));

        Booking booking = bookingRepository.findById(req.getBookingId())
                .orElseThrow(() -> new ResourceNotFoundException("Booking", req.getBookingId()));

        if (!booking.getRenter().getId().equals(user.getId())) {
            throw new ForbiddenException("Only the renter can make payment for this booking");
        }

        if (booking.getStatus() != BookingStatus.PENDING) {
            throw new BusinessException("Payment can only be made for PENDING bookings");
        }

        // Reuse existing pending order for idempotency on retries
        Optional<Payment> existingPending = paymentRepository.findByBookingIdAndPaymentTypeAndStatus(
                booking.getId(), "BOOKING", "PENDING");
        if (existingPending.isPresent()) {
            Payment existing = existingPending.get();
            return PaymentOrderResponse.builder()
                    .orderId(existing.getGatewayOrderId())
                    .amount(existing.getAmount())
                    .currency(currency)
                    .keyId(keyId)
                    .build();
        }

        if (razorpayClient == null) {
            throw new BusinessException("Payment gateway is not initialized");
        }

        try {
            long amountInPaise = booking.getTotalAmount()
                    .multiply(new BigDecimal("100"))
                    .setScale(0, RoundingMode.HALF_UP)
                    .longValueExact();

            JSONObject orderRequest = new JSONObject();
            orderRequest.put("amount", amountInPaise);
            orderRequest.put("currency", currency);
            orderRequest.put("receipt", "txn_" + booking.getId());

            Order order = razorpayClient.orders.create(orderRequest);
            String orderId = order.get("id");

            Payment payment = Payment.builder()
                    .booking(booking)
                    .paymentType("BOOKING")
                    .amount(booking.getTotalAmount())
                    .status("PENDING")
                    .gateway("RAZORPAY")
                    .gatewayOrderId(orderId)
                    .build();

            paymentRepository.save(payment);

            return PaymentOrderResponse.builder()
                    .orderId(orderId)
                    .amount(booking.getTotalAmount())
                    .currency(currency)
                    .keyId(keyId)
                    .build();

        } catch (BusinessException e) {
            throw e;
        } catch (Exception e) {
            log.error("Error creating Razorpay order", e);
            throw new BusinessException("Failed to create payment order");
        }
    }

    @Transactional
    public void verifyPayment(PaymentVerifyRequest req, String userEmail) {
        User caller = userRepository.findByEmail(userEmail)
                .orElseThrow(() -> new BusinessException("User not found"));

        Payment payment = paymentRepository.findByGatewayOrderId(req.getRazorpayOrderId())
                .orElseThrow(() -> new BusinessException("Payment order not found"));

        Booking booking = payment.getBooking();
        if (!booking.getRenter().getId().equals(caller.getId())) {
            throw new ForbiddenException("Not authorized to verify payment for this booking");
        }

        if (booking.getStatus() != BookingStatus.PENDING) {
            throw new BusinessException("Booking is no longer in PENDING state");
        }

        if (!"PENDING".equals(payment.getStatus())) {
            throw new BusinessException("Payment is already processed");
        }

        if (keySecret == null || keySecret.isBlank()) {
            throw new BusinessException("Payment gateway is not configured");
        }

        try {
            JSONObject options = new JSONObject();
            options.put("razorpay_order_id", req.getRazorpayOrderId());
            options.put("razorpay_payment_id", req.getRazorpayPaymentId());
            options.put("razorpay_signature", req.getRazorpaySignature());

            boolean isValid = verifyRazorpaySignature(options);

            if (isValid) {
                payment.setStatus("SUCCESS");
                payment.setGatewayPaymentId(req.getRazorpayPaymentId());
                payment.setGatewaySignature(req.getRazorpaySignature());
                paymentRepository.save(payment);

                booking.setStatus(BookingStatus.CONFIRMED);
                Booking savedBooking = bookingRepository.save(booking);
                notificationService.notifyBookingConfirmed(savedBooking);
                log.info("Payment successful for booking {}", booking.getId());
            } else {
                payment.setStatus("FAILED");
                paymentRepository.save(payment);
                throw new BusinessException("Payment signature verification failed");
            }
        } catch (BusinessException e) {
            throw e;
        } catch (Exception e) {
            log.error("Error verifying payment signature", e);
            payment.setStatus("FAILED");
            paymentRepository.save(payment);
            throw new BusinessException("Payment verification failed");
        }
    }

    protected boolean verifyRazorpaySignature(JSONObject options) throws Exception {
        return Utils.verifyPaymentSignature(options, keySecret);
    }

    @Transactional
    public void refundPayment(Long bookingId) {
        if (paymentRepository.findByBookingIdAndPaymentTypeAndStatus(bookingId, "REFUND", "SUCCESS").isPresent()) {
            log.info("Refund already processed for booking: {}", bookingId);
            return;
        }

        Payment originalPayment = paymentRepository.findByBookingIdAndPaymentTypeAndStatus(bookingId, "BOOKING", "SUCCESS")
                .orElseThrow(() -> new BusinessException("No successful payment found to refund"));

        if (razorpayClient == null) {
            throw new BusinessException("Payment gateway is not initialized");
        }

        try {
            JSONObject refundRequest = new JSONObject();
            long amountInPaise = originalPayment.getAmount()
                    .multiply(new BigDecimal("100"))
                    .setScale(0, RoundingMode.HALF_UP)
                    .longValueExact();
            refundRequest.put("amount", amountInPaise);
            refundRequest.put("receipt", "ref_" + bookingId);

            Refund refund = razorpayClient.payments.refund(originalPayment.getGatewayPaymentId(), refundRequest);

            originalPayment.setStatus("REFUNDED");
            paymentRepository.save(originalPayment);

            Payment refundPayment = Payment.builder()
                    .booking(originalPayment.getBooking())
                    .paymentType("REFUND")
                    .amount(originalPayment.getAmount())
                    .status("SUCCESS")
                    .gateway("RAZORPAY")
                    .gatewayPaymentId(refund.get("id"))
                    .build();

            paymentRepository.save(refundPayment);
            log.info("Successfully processed refund for booking: {}", bookingId);
        } catch (BusinessException e) {
            throw e;
        } catch (Exception e) {
            log.error("Error processing Razorpay refund", e);
            throw new BusinessException("Failed to process refund");
        }
    }
}
