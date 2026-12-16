package com.rently.service;

import com.rently.dto.notification.EmailNotificationEvent;
import com.rently.model.Booking;
import com.rently.model.User;
import com.rently.model.Vehicle;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.scheduling.annotation.Async;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class NotificationServiceTest {

    @Mock private ApplicationEventPublisher eventPublisher;
    @Mock private JavaMailSender mailSender;

    @InjectMocks
    private NotificationService notificationService;

    @Test
    void emailNotificationMethodsRunSynchronouslyInCallerTransactionAndPublishSnapshotEvents() throws NoSuchMethodException {
        assertNull(NotificationService.class.getMethod("notifyNewBooking", Booking.class).getAnnotation(Async.class));
        assertNull(NotificationService.class.getMethod("notifyBookingConfirmed", Booking.class).getAnnotation(Async.class));
        assertNull(NotificationService.class.getMethod("notifyRideStarted", Booking.class).getAnnotation(Async.class));
        assertNull(NotificationService.class.getMethod("notifyRideCompleted", Booking.class).getAnnotation(Async.class));
        assertNull(NotificationService.class.getMethod("notifyNewChatMessage", User.class, String.class).getAnnotation(Async.class));

        User owner = User.builder().id(1L).name("Owner").email("owner@test.com").build();
        User renter = User.builder().id(2L).name("Renter").email("renter@test.com").build();
        Vehicle vehicle = Vehicle.builder().id(3L).brand("Honda").model("Activa").build();
        Booking booking = Booking.builder()
                .id(10L)
                .bookingCode("RNT-10")
                .owner(owner)
                .renter(renter)
                .vehicle(vehicle)
                .startTime(LocalDateTime.now().plusDays(1))
                .endTime(LocalDateTime.now().plusDays(1).plusHours(2))
                .totalAmount(new BigDecimal("400.00"))
                .ownerPayout(new BigDecimal("300.00"))
                .pickupLocation("MG Road")
                .build();

        notificationService.notifyRideCompleted(booking);

        ArgumentCaptor<EmailNotificationEvent> captor = ArgumentCaptor.forClass(EmailNotificationEvent.class);
        verify(eventPublisher, times(2)).publishEvent(captor.capture());

        List<EmailNotificationEvent> events = captor.getAllValues();
        assertEquals("renter@test.com", events.get(0).to());
        assertEquals("owner@test.com", events.get(1).to());
        assertTrue(events.get(1).body().contains("300.00"));
    }

    @Test
    void listenerDeliversAfterCommitAsynchronouslyAndSwallowsMailErrors() throws NoSuchMethodException {
        var method = NotificationEventListener.class.getMethod("onEmailNotification", EmailNotificationEvent.class);
        assertNotNull(method.getAnnotation(Async.class));
        TransactionalEventListener txListener = method.getAnnotation(TransactionalEventListener.class);
        assertNotNull(txListener);
        assertEquals(TransactionPhase.AFTER_COMMIT, txListener.phase());

        NotificationEventListener listener = new NotificationEventListener(mailSender);
        ReflectionTestUtils.setField(listener, "fromEmail", "noreply@rently.com");

        listener.onEmailNotification(new EmailNotificationEvent("user@test.com", "Subj", "Body"));
        verify(mailSender).send(any(SimpleMailMessage.class));

        doThrow(new RuntimeException("SMTP down")).when(mailSender).send(any(SimpleMailMessage.class));
        assertDoesNotThrow(() ->
                listener.onEmailNotification(new EmailNotificationEvent("user@test.com", "Subj", "Body")));
    }
}
