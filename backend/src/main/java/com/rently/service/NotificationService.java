package com.rently.service;

import com.rently.dto.notification.EmailNotificationEvent;
import com.rently.model.Booking;
import com.rently.model.User;
import com.rently.model.Vehicle;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;

@Slf4j
@Service
@RequiredArgsConstructor
public class NotificationService {

    private final ApplicationEventPublisher eventPublisher;

    @Value("${twilio.account-sid:}")
    private String twilioSid;

    @Value("${twilio.auth-token:}")
    private String twilioToken;

    @Value("${twilio.from-number:}")
    private String twilioFrom;

    public void notifyNewBooking(Booking booking) {
        if (booking == null || booking.getOwner() == null) {
            return;
        }
        User owner = booking.getOwner();
        User renter = booking.getRenter();
        Vehicle vehicle = booking.getVehicle();

        String subject = "New Booking Request — " + booking.getBookingCode();
        String body = String.format(
                "Hi %s,\n\nYou have a new booking request!\n\nBooking Code: %s\nVehicle: %s %s\nRenter: %s\nFrom: %s\nTo: %s\nTotal: ₹%.2f\n\nLog in to confirm or reject.",
                owner.getName(),
                booking.getBookingCode(),
                vehicle != null ? vehicle.getBrand() : "",
                vehicle != null ? vehicle.getModel() : "",
                renter != null ? renter.getName() : "",
                booking.getStartTime(),
                booking.getEndTime(),
                booking.getTotalAmount() != null ? booking.getTotalAmount() : BigDecimal.ZERO
        );
        publishEmail(owner.getEmail(), subject, body);
    }

    public void notifyBookingConfirmed(Booking booking) {
        if (booking == null || booking.getRenter() == null) {
            return;
        }
        User renter = booking.getRenter();
        User owner = booking.getOwner();
        Vehicle vehicle = booking.getVehicle();

        String subject = "Booking Confirmed ✅ — " + booking.getBookingCode();
        String body = String.format(
                "Hi %s,\n\nYour booking has been confirmed!\n\nBooking Code: %s\nVehicle: %s %s\nOwner: %s\nPickup: %s\n\nEnjoy your ride! 🏍️",
                renter.getName(),
                booking.getBookingCode(),
                vehicle != null ? vehicle.getBrand() : "",
                vehicle != null ? vehicle.getModel() : "",
                owner != null ? owner.getName() : "",
                booking.getPickupLocation()
        );
        publishEmail(renter.getEmail(), subject, body);
    }

    public void notifyRideStarted(Booking booking) {
        if (booking == null || booking.getOwner() == null) {
            return;
        }
        User owner = booking.getOwner();
        User renter = booking.getRenter();
        Vehicle vehicle = booking.getVehicle();

        log.info("Ride started notification for booking: {}", booking.getBookingCode());
        publishEmail(
                owner.getEmail(),
                "Ride Started — " + booking.getBookingCode(),
                String.format("Hi %s, %s has started the ride for %s %s.",
                        owner.getName(),
                        renter != null ? renter.getName() : "Renter",
                        vehicle != null ? vehicle.getBrand() : "",
                        vehicle != null ? vehicle.getModel() : "")
        );
    }

    public void notifyRideCompleted(Booking booking) {
        if (booking == null) {
            return;
        }
        User renter = booking.getRenter();
        User owner = booking.getOwner();

        if (renter != null) {
            publishEmail(
                    renter.getEmail(),
                    "Ride Completed 🎉 — " + booking.getBookingCode(),
                    String.format("Hi %s, your ride is complete! Please submit the post-ride inspection and leave a review.",
                            renter.getName())
            );
        }

        if (owner != null) {
            BigDecimal payout = booking.getOwnerPayout() != null ? booking.getOwnerPayout() : BigDecimal.ZERO;
            publishEmail(
                    owner.getEmail(),
                    "Ride Completed — Payout Initiated",
                    String.format("Hi %s, your ride is complete. Payout of ₹%.2f will be processed within 24 hours.",
                            owner.getName(), payout)
            );
        }
    }

    @Async
    public void sendSosSmS(String toPhone, String contactName, String renterName,
                            BigDecimal lat, BigDecimal lng) {
        if (twilioSid == null || twilioSid.isBlank()) {
            log.warn("Twilio not configured — SOS SMS not sent to {}", toPhone);
            return;
        }
        try {
            com.twilio.Twilio.init(twilioSid, twilioToken);
            String body = String.format(
                    "🆘 EMERGENCY ALERT from Rently!\n%s has triggered an SOS.\nLocation: https://maps.google.com/?q=%s,%s\nPlease call them immediately.",
                    renterName, lat, lng
            );
            com.twilio.rest.api.v2010.account.Message.creator(
                    new com.twilio.type.PhoneNumber(toPhone),
                    new com.twilio.type.PhoneNumber(twilioFrom),
                    body
            ).create();
            log.info("SOS SMS sent to {}", toPhone);
        } catch (Exception ex) {
            log.error("Failed to send SOS SMS: {}", ex.getMessage());
        }
    }

    public void notifyNewChatMessage(User receiver, String senderName) {
        if (receiver == null) {
            return;
        }
        String subject = "New Message from " + senderName;
        String body = String.format(
                "Hi %s,\n\nYou have received a new message from %s on Rently. Log in to reply.",
                receiver.getName(), senderName
        );
        publishEmail(receiver.getEmail(), subject, body);
    }

    private void publishEmail(String to, String subject, String body) {
        if (to == null || to.isBlank()) {
            return;
        }
        eventPublisher.publishEvent(new EmailNotificationEvent(to, subject, body));
    }
}
