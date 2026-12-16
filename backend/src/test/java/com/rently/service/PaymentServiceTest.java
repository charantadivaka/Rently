package com.rently.service;

import com.rently.dto.payment.CreateOrderRequest;
import com.rently.dto.payment.PaymentOrderResponse;
import com.rently.dto.payment.PaymentVerifyRequest;
import com.rently.exception.BusinessException;
import com.rently.exception.ForbiddenException;
import com.rently.model.Booking;
import com.rently.model.Payment;
import com.rently.model.User;
import com.rently.model.enums.BookingStatus;
import com.rently.repository.BookingRepository;
import com.rently.repository.PaymentRepository;
import com.rently.repository.UserRepository;
import org.json.JSONObject;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class PaymentServiceTest {

    @Mock private PaymentRepository paymentRepository;
    @Mock private BookingRepository bookingRepository;
    @Mock private UserRepository userRepository;
    @Mock private NotificationService notificationService;

    private PaymentService paymentService;
    private User renter;
    private User outsider;
    private Booking booking;
    private Payment pendingPayment;

    @BeforeEach
    void setUp() {
        paymentService = new PaymentService(paymentRepository, bookingRepository, userRepository, notificationService) {
            @Override
            protected boolean verifyRazorpaySignature(JSONObject options) {
                return "valid_sig".equals(options.optString("razorpay_signature"));
            }
        };
        ReflectionTestUtils.setField(paymentService, "keyId", "rzp_test_key");
        ReflectionTestUtils.setField(paymentService, "keySecret", "rzp_test_secret");
        ReflectionTestUtils.setField(paymentService, "currency", "INR");

        renter = User.builder().id(1L).email("renter@test.com").build();
        outsider = User.builder().id(9L).email("outsider@test.com").build();
        booking = Booking.builder().id(10L).renter(renter).status(BookingStatus.PENDING).totalAmount(new BigDecimal("500.00")).build();
        pendingPayment = Payment.builder()
                .id(100L)
                .booking(booking)
                .paymentType("BOOKING")
                .amount(new BigDecimal("500.00"))
                .status("PENDING")
                .gatewayOrderId("order_123")
                .build();
    }

    @Test
    void createOrderShouldReuseExistingPendingOrder() {
        CreateOrderRequest req = new CreateOrderRequest();
        req.setBookingId(10L);

        when(userRepository.findByEmail("renter@test.com")).thenReturn(Optional.of(renter));
        when(bookingRepository.findById(10L)).thenReturn(Optional.of(booking));
        when(paymentRepository.findByBookingIdAndPaymentTypeAndStatus(10L, "BOOKING", "PENDING"))
                .thenReturn(Optional.of(pendingPayment));

        PaymentOrderResponse resp = paymentService.createOrder(req, "renter@test.com");

        assertEquals("order_123", resp.getOrderId());
        assertEquals("rzp_test_key", resp.getKeyId());
        verify(paymentRepository, never()).save(any());
    }

    @Test
    void verifyPaymentShouldRejectNonRenterCaller() {
        PaymentVerifyRequest req = new PaymentVerifyRequest();
        req.setRazorpayOrderId("order_123");
        req.setRazorpayPaymentId("pay_123");
        req.setRazorpaySignature("valid_sig");

        when(userRepository.findByEmail("outsider@test.com")).thenReturn(Optional.of(outsider));
        when(paymentRepository.findByGatewayOrderId("order_123")).thenReturn(Optional.of(pendingPayment));

        assertThrows(ForbiddenException.class, () -> paymentService.verifyPayment(req, "outsider@test.com"));
    }

    @Test
    void verifyPaymentShouldRejectNonPendingBooking() {
        booking.setStatus(BookingStatus.CANCELLED);
        PaymentVerifyRequest req = new PaymentVerifyRequest();
        req.setRazorpayOrderId("order_123");
        req.setRazorpayPaymentId("pay_123");
        req.setRazorpaySignature("valid_sig");

        when(userRepository.findByEmail("renter@test.com")).thenReturn(Optional.of(renter));
        when(paymentRepository.findByGatewayOrderId("order_123")).thenReturn(Optional.of(pendingPayment));

        assertThrows(BusinessException.class, () -> paymentService.verifyPayment(req, "renter@test.com"));
    }

    @Test
    void verifyPaymentSuccessShouldConfirmBookingAndNotify() {
        PaymentVerifyRequest req = new PaymentVerifyRequest();
        req.setRazorpayOrderId("order_123");
        req.setRazorpayPaymentId("pay_123");
        req.setRazorpaySignature("valid_sig");

        when(userRepository.findByEmail("renter@test.com")).thenReturn(Optional.of(renter));
        when(paymentRepository.findByGatewayOrderId("order_123")).thenReturn(Optional.of(pendingPayment));
        when(bookingRepository.save(any(Booking.class))).thenAnswer(inv -> inv.getArgument(0));

        paymentService.verifyPayment(req, "renter@test.com");

        assertEquals("SUCCESS", pendingPayment.getStatus());
        assertEquals(BookingStatus.CONFIRMED, booking.getStatus());
        verify(notificationService).notifyBookingConfirmed(booking);
    }

    @Test
    void refundPaymentShouldSkipWhenRefundAlreadyExists() {
        Payment existingRefund = Payment.builder().id(200L).booking(booking).paymentType("REFUND").status("SUCCESS").build();
        when(paymentRepository.findByBookingIdAndPaymentTypeAndStatus(10L, "REFUND", "SUCCESS"))
                .thenReturn(Optional.of(existingRefund));

        paymentService.refundPayment(10L);

        verify(paymentRepository, never()).findByBookingIdAndPaymentTypeAndStatus(10L, "BOOKING", "SUCCESS");
        verify(paymentRepository, never()).save(any());
    }

    @Test
    void refundPaymentShouldMarkOriginalPaymentAsRefunded() throws Exception {
        Payment paid = Payment.builder()
                .id(101L).booking(booking).paymentType("BOOKING").amount(new BigDecimal("500.00"))
                .status("SUCCESS").gatewayPaymentId("pay_123").build();
        com.razorpay.RazorpayClient mockClient = mock(com.razorpay.RazorpayClient.class);
        com.razorpay.PaymentClient mockPaymentClient = mock(com.razorpay.PaymentClient.class);
        mockClient.payments = mockPaymentClient;
        com.razorpay.Refund mockRefund = mock(com.razorpay.Refund.class);
        when(mockRefund.get("id")).thenReturn("rfnd_123");
        when(mockPaymentClient.refund(eq("pay_123"), any(JSONObject.class))).thenReturn(mockRefund);
        ReflectionTestUtils.setField(paymentService, "razorpayClient", mockClient);

        when(paymentRepository.findByBookingIdAndPaymentTypeAndStatus(10L, "REFUND", "SUCCESS"))
                .thenReturn(Optional.empty());
        when(paymentRepository.findByBookingIdAndPaymentTypeAndStatus(10L, "BOOKING", "SUCCESS"))
                .thenReturn(Optional.of(paid));

        paymentService.refundPayment(10L);

        assertEquals("REFUNDED", paid.getStatus());
        verify(paymentRepository, times(2)).save(any(Payment.class));
    }
}
