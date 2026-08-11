package com.rently.service;

import com.razorpay.Order;
import com.razorpay.RazorpayClient;
import com.razorpay.Refund;
import com.razorpay.Utils;
import com.rently.dto.payment.CreateOrderRequest;
import com.rently.dto.payment.PaymentOrderResponse;
import com.rently.dto.payment.PaymentVerifyRequest;
import com.rently.exception.BusinessException;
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

@Slf4j
@Service
@RequiredArgsConstructor
public class PaymentService {

    private final PaymentRepository paymentRepository;
    private final BookingRepository bookingRepository;
    private final UserRepository userRepository;

    @Value("${razorpay.key-id}")
    private String keyId;

    @Value("${razorpay.key-secret}")
    private String keySecret;

    @Value("${razorpay.currency:INR}")
    private String currency;

    private RazorpayClient razorpayClient;

    @PostConstruct
    public void init() {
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
            throw new BusinessException("Only the renter can make payment for this booking");
        }

        if (booking.getStatus() != BookingStatus.PENDING) {
            throw new BusinessException("Payment can only be made for PENDING bookings");
        }

        try {
            if (razorpayClient == null) {
                throw new BusinessException("Payment gateway is not initialized");
            }

            // Razorpay takes amount in smallest unit (e.g. paise for INR)
            long amountInPaise = booking.getTotalAmount().multiply(new BigDecimal("100")).longValue();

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
                    .build();

        } catch (Exception e) {
            log.error("Error creating Razorpay order", e);
            throw new BusinessException("Failed to create payment order");
        }
    }

    @Transactional
    public void verifyPayment(PaymentVerifyRequest req) {
        Payment payment = paymentRepository.findByGatewayOrderId(req.getRazorpayOrderId())
                .orElseThrow(() -> new BusinessException("Payment order not found"));

        if (!"PENDING".equals(payment.getStatus())) {
            throw new BusinessException("Payment is already processed");
        }

        try {
            JSONObject options = new JSONObject();
            options.put("razorpay_order_id", req.getRazorpayOrderId());
            options.put("razorpay_payment_id", req.getRazorpayPaymentId());
            options.put("razorpay_signature", req.getRazorpaySignature());

            boolean isValid = Utils.verifyPaymentSignature(options, keySecret);

            if (isValid) {
                payment.setStatus("SUCCESS");
                payment.setGatewayPaymentId(req.getRazorpayPaymentId());
                payment.setGatewaySignature(req.getRazorpaySignature());
                paymentRepository.save(payment);
                
                Booking booking = payment.getBooking();
                booking.setStatus(BookingStatus.CONFIRMED);
                bookingRepository.save(booking);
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
    @Transactional
    public void refundPayment(Long bookingId) {
        Payment originalPayment = paymentRepository.findByBookingIdAndPaymentTypeAndStatus(bookingId, "BOOKING", "SUCCESS")
                .orElseThrow(() -> new BusinessException("No successful payment found to refund"));

        try {
            if (razorpayClient == null) {
                throw new BusinessException("Payment gateway is not initialized");
            }

            JSONObject refundRequest = new JSONObject();
            // Refund full amount (amount in paise)
            long amountInPaise = originalPayment.getAmount().multiply(new BigDecimal("100")).longValue();
            refundRequest.put("amount", amountInPaise);
            refundRequest.put("receipt", "ref_" + bookingId);

            Refund refund = razorpayClient.payments.refund(originalPayment.getGatewayPaymentId(), refundRequest);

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
        } catch (Exception e) {
            log.error("Error processing Razorpay refund", e);
            throw new BusinessException("Failed to process refund");
        }
    }
}
