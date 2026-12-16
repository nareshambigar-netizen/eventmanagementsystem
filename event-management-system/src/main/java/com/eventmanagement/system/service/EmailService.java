package com.eventmanagement.system.service;

import org.springframework.stereotype.Service;
import org.springframework.beans.factory.annotation.Value;

@Service
public class EmailService {

    private final EmailDeliveryQueue deliveryQueue;
    private final String mailUsername;
    private final String mailPassword;

    public EmailService(
            EmailDeliveryQueue deliveryQueue,
            @Value("${spring.mail.username:}") String mailUsername,
            @Value("${spring.mail.password:}") String mailPassword) {
        this.deliveryQueue = deliveryQueue;
        this.mailUsername = mailUsername;
        this.mailPassword = mailPassword;
    }

    public boolean isMailTransportConfigured() {
        return mailUsername != null && !mailUsername.isBlank()
                && mailPassword != null && !mailPassword.isBlank();
    }
public void sendEventRescheduledEmail(
        String recipient,
        String participantName,
        String eventName,
        String venue,
        String eventDate,
        String startTime,
        String endTime) {

    String subject = "Event Schedule Updated - " + eventName;

    String message =
            "Hello " + participantName + ",\n\n"
            + "The details of an event you registered for have changed.\n\n"
            + "Event Name: " + eventName + "\n"
            + "Updated Venue: " + venue + "\n"
            + "Updated Event Date: " + eventDate + "\n"
            + "Updated Start Time: " + startTime + "\n"
            + "Updated End Time: " + endTime + "\n\n"
            + "Your existing registration remains unchanged.\n"
            + "If you have already paid, you do not need to pay again "
            + "because of this schedule change.\n\n"
            + "Please check the updated event details.\n\n"
            + "Regards,\n"
            + "Event Management System";

    sendEmail(recipient, subject, message);
}
    // General email method
    public void sendEmail(
            String recipient,
            String subject,
            String message) {

        if (recipient == null || recipient.isBlank()) {
            throw new IllegalArgumentException(
                    "Recipient email is required");
        }

        deliveryQueue.enqueue(recipient, subject, message);
    }

    // Password reset email
    public void sendPasswordResetEmail(
            String recipient,
            String userName,
            String resetCode) {

        String subject = "Password Reset Request - EventSphere";

        String message =
                "Hello " + (userName != null ? userName : "User") + ",\n\n"
                + "You recently requested to reset your password for your EventSphere account.\n\n"
                + "Your Password Reset Code is: " + resetCode + "\n\n"
                + "This code is valid for 15 minutes. If you did not make this request, please ignore this email.\n\n"
                + "Regards,\n"
                + "EventSphere Team";

        sendEmail(recipient, subject, message);
    }

    // Account creation email
    public void sendAccountCreatedEmail(
            String recipient,
            String userName,
            String role) {

        String subject = "Welcome to EventSphere!";

        String message =
                "Hello " + (userName != null ? userName : "User") + ",\n\n"
                + "Your EventSphere account has been created successfully!\n\n"
                + "Account Type: " + role + "\n"
                + "Email: " + recipient + "\n\n"
                + "You can now log in, discover campus events, participate in competitions, and manage your registrations.\n\n"
                + "Regards,\n"
                + "EventSphere Team";

        sendEmail(recipient, subject, message);
    }

    // Registration confirmation email
    public void sendRegistrationEmail(
            String recipient,
            String participantName,
            String eventName) {

        String subject = "Event Registration Confirmation";

        String message =
                "Hello " + participantName + ",\n\n"
                + "Congratulations! Your event registration "
                + "was successful.\n\n"
                + "Event Name: " + eventName + "\n\n"
                + "Your registration has been recorded successfully.\n\n"
                + "Thank you for registering. We look forward "
                + "to seeing you at the event!\n\n"
                + "Regards,\n"
                + "Event Management System";

        sendEmail(recipient, subject, message);
    }

    // Official Registration & Payment Receipt Email
    public void sendOfficialReceiptEmail(
            String recipient,
            String participantName,
            String eventName,
            String ticketCode,
            String date,
            String time,
            String venue,
            String fee,
            String teamInfo) {

        String subject = "Official Registration Receipt & Ticket Pass - " + eventName;
        String message =
                "====================================================\n"
                + "       EVENTSPHERE OFFICIAL REGISTRATION RECEIPT    \n"
                + "====================================================\n\n"
                + "Dear " + participantName + ",\n\n"
                + "Thank you for registering. Below are your official event\n"
                + "entry pass and receipt details:\n\n"
                + "----------------------------------------------------\n"
                + "TICKET / PASS CODE: " + ticketCode + "\n"
                + "EVENT:              " + eventName + "\n"
                + "DATE & TIME:        " + date + (time != null ? " at " + time : "") + "\n"
                + "VENUE:              " + venue + "\n"
                + "REGISTRATION FEE:   " + fee + "\n"
                + (teamInfo != null && !teamInfo.isBlank() ? "TEAM DETAILS:       " + teamInfo + "\n" : "")
                + "STATUS:             CONFIRMED / ACTIVE\n"
                + "----------------------------------------------------\n\n"
                + "Please present your Ticket Code or QR Pass at the venue.\n\n"
                + "You can also view and download your full printable pass\n"
                + "anytime in your EventSphere portal under 'My Passes'.\n\n"
                + "Warm regards,\n"
                + "EventSphere Administration Team\n";

        sendEmail(recipient, subject, message);
    }

    // Payment confirmation or failure email
    public void sendPaymentEmail(
            String recipient,
            String participantName,
            String eventName,
            String amount,
            boolean success) {

        String subject;
        String message;

        if (success) {
            subject = "Payment Successful - Event Management System";

            message =
                    "Hello " + participantName + ",\n\n"
                    + "Your payment has been confirmed successfully.\n\n"
                    + "Event Name: " + eventName + "\n"
                    + "Amount Paid: Rs. " + amount + "\n\n"
                    + "Please keep this email for your records.\n\n"
                    + "Thank you!\n\n"
                    + "Regards,\n"
                    + "Event Management System";

        } else {
            subject = "Payment Failed - Event Management System";

            message =
                    "Hello " + participantName + ",\n\n"
                    + "Unfortunately, your payment could not be completed.\n\n"
                    + "Event Name: " + eventName + "\n"
                    + "Amount: Rs. " + amount + "\n\n"
                    + "Please try again. If the amount was deducted, "
                    + "contact support before making another payment.\n\n"
                    + "Regards,\n"
                    + "Event Management System";
        }

        sendEmail(recipient, subject, message);
    }

    // Event cancellation email
    public void sendEventCancellationEmail(
            String recipient,
            String participantName,
            String eventName) {

        String subject = "Event Cancelled - " + eventName;

        String message =
                "Hello " + participantName + ",\n\n"
                + "We regret to inform you that the following "
                + "event has been cancelled.\n\n"
                + "Event Name: " + eventName + "\n\n"
                + "We apologize for the inconvenience.\n"
                + "Please contact the event administrator if you "
                + "have any questions regarding this cancellation.\n\n"
                + "Regards,\n"
                + "Event Management System";

        sendEmail(recipient, subject, message);
    }

    // Event registration schedule update email
    public void sendEventRescheduledEmail(
            String recipient,
            String participantName,
            String eventName,
            String venue,
            String registrationStart,
            String registrationEnd) {

        String subject = "Event Registration Schedule Updated - "
                + eventName;

        String message =
                "Hello " + participantName + ",\n\n"
                + "The registration schedule for the following "
                + "event has been updated.\n\n"
                + "Event Name: " + eventName + "\n"
                + "Venue: " + venue + "\n"
                + "Registration Start: " + registrationStart + "\n"
                + "Registration End: " + registrationEnd + "\n\n"
                + "Please check the updated event information.\n\n"
                + "Regards,\n"
                + "Event Management System";

        sendEmail(recipient, subject, message);
    }
}
