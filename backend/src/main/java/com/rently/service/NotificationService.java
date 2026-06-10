package com.rently.service;

import com.rently.model.Booking;
import com.rently.model.User;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;

@Slf4j
@Service
@RequiredArgsConstructor
public class NotificationService {

    private final JavaMailSender mailSender;

    @Value("${spring.mail.username}")
    private String fromEmail;

    @Value("${twilio.account-sid:}")
    private String twilioSid;

    @Value("${twilio.auth-token:}")
    private String twilioToken;

    @Value("${twilio.from-number:}")
    private String twilioFrom;

    @Async
    public void notifyNewBooking(Booking booking) {
        String subject = "New Booking Request — " + booking.getBookingCode();
        String body = String.format(
                "Hi %s,\n\nYou have a new booking request!\n\nBooking Code: %s\nVehicle: %s %s\nRenter: %s\nFrom: %s\nTo: %s\nTotal: ₹%.2f\n\nLog in to confirm or reject.",
                booking.getOwner().getName(),
                booking.getBookingCode(),
                booking.getVehicle().getBrand(), booking.getVehicle().getModel(),
                booking.getRenter().getName(),
                booking.getStartTime(), booking.getEndTime(),
                booking.getTotalAmount()
        );
        sendEmail(booking.getOwner().getEmail(), subject, body);
    }

    @Async
    public void notifyBookingConfirmed(Booking booking) {
        String subject = "Booking Confirmed ✅ — " + booking.getBookingCode();
        String body = String.format(
                "Hi %s,\n\nYour booking has been confirmed!\n\nBooking Code: %s\nVehicle: %s %s\nOwner: %s\nPickup: %s\n\nEnjoy your ride! 🏍️",
                booking.getRenter().getName(),
                booking.getBookingCode(),
                booking.getVehicle().getBrand(), booking.getVehicle().getModel(),
                booking.getOwner().getName(),
                booking.getPickupLocation()
        );
        sendEmail(booking.getRenter().getEmail(), subject, body);
    }

    @Async
    public void notifyRideStarted(Booking booking) {
        log.info("Ride started notification for booking: {}", booking.getBookingCode());
        sendEmail(booking.getOwner().getEmail(),
                "Ride Started — " + booking.getBookingCode(),
                String.format("Hi %s, %s has started the ride for %s %s.",
                        booking.getOwner().getName(),
                        booking.getRenter().getName(),
                        booking.getVehicle().getBrand(),
                        booking.getVehicle().getModel()));
    }

    @Async
    public void notifyRideCompleted(Booking booking) {
        // Notify renter
        sendEmail(booking.getRenter().getEmail(),
                "Ride Completed 🎉 — " + booking.getBookingCode(),
                String.format("Hi %s, your ride is complete! Please submit the post-ride inspection and leave a review.",
                        booking.getRenter().getName()));

        // Notify owner
        sendEmail(booking.getOwner().getEmail(),
                "Ride Completed — Payout Initiated",
                String.format("Hi %s, your ride is complete. Payout of ₹%.2f will be processed within 24 hours.",
                        booking.getOwner().getName(), booking.getOwnerPayout()));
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

    @Async
    public void notifyNewChatMessage(User receiver, String senderName) {
        String subject = "New Message from " + senderName;
        String body = String.format(
                "Hi %s,\n\nYou have received a new message from %s on Rently. Log in to reply.",
                receiver.getName(), senderName
        );
        sendEmail(receiver.getEmail(), subject, body);
    }

    private void sendEmail(String to, String subject, String body) {
        try {
            SimpleMailMessage msg = new SimpleMailMessage();
            msg.setFrom(fromEmail);
            msg.setTo(to);
            msg.setSubject(subject);
            msg.setText(body);
            mailSender.send(msg);
        } catch (Exception ex) {
            log.error("Failed to send email to {}: {}", to, ex.getMessage());
        }
    }
}
