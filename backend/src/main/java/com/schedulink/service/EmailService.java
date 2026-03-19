package com.schedulink.service;

import com.schedulink.model.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import jakarta.mail.internet.MimeMessage;
import java.time.format.DateTimeFormatter;

@Service
@RequiredArgsConstructor
@Slf4j
public class EmailService {

    private final JavaMailSender mailSender;

    @Value("${spring.mail.username}")
    private String fromAddress;

    private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("dd MMM yyyy, hh:mm a");

    // ─── OTP Email ────────────────────────────────────────────────────────────

    @Async
    public void sendOtp(String to, String otp, OtpToken.OtpPurpose purpose) {
        String subject = purpose == OtpToken.OtpPurpose.EMAIL_VERIFICATION
                ? "Schedulink — Verify your email"
                : "Schedulink — Password reset OTP";

        String purposeText = purpose == OtpToken.OtpPurpose.EMAIL_VERIFICATION
                ? "Use the code below to verify your email address."
                : "Use the code below to reset your password.";

        String html = """
            <div style="font-family:'Segoe UI',Arial,sans-serif;max-width:480px;margin:auto;background:#f8f9fa;border-radius:12px;overflow:hidden;">
              <div style="background:#4f46e5;padding:24px 32px;">
                <h1 style="color:#fff;margin:0;font-size:22px;font-weight:700;">Schedulink</h1>
              </div>
              <div style="padding:32px;">
                <p style="color:#334155;margin:0 0 24px;font-size:15px;">%s</p>
                <div style="background:#fff;border:2px solid #e2e8f0;border-radius:12px;padding:28px;text-align:center;margin-bottom:24px;">
                  <p style="color:#64748b;font-size:13px;margin:0 0 8px;">Your one-time code</p>
                  <span style="font-size:42px;font-weight:800;letter-spacing:10px;color:#4f46e5;font-family:monospace;">%s</span>
                </div>
                <p style="color:#94a3b8;font-size:13px;margin:0;">This code expires in <strong>10 minutes</strong>. Never share it with anyone.</p>
              </div>
              <div style="background:#f1f5f9;padding:16px 32px;text-align:center;">
                <p style="color:#94a3b8;font-size:12px;margin:0;">© 2026 Schedulink · GTE Team 1</p>
              </div>
            </div>
            """.formatted(purposeText, otp);

        sendHtml(to, subject, html);
    }

    // ─── Booking Confirmation ─────────────────────────────────────────────────

    @Async
    public void sendBookingConfirmation(String to, Booking booking, Provider provider, Slot slot) {
        String html = """
            <div style="font-family:'Segoe UI',Arial,sans-serif;max-width:480px;margin:auto;background:#f8f9fa;border-radius:12px;overflow:hidden;">
              <div style="background:#4f46e5;padding:24px 32px;">
                <h1 style="color:#fff;margin:0;font-size:22px;font-weight:700;">Schedulink</h1>
              </div>
              <div style="padding:32px;">
                <div style="background:#ecfdf5;border:1px solid #6ee7b7;border-radius:8px;padding:12px 16px;margin-bottom:24px;">
                  <p style="color:#065f46;font-weight:600;margin:0;">✓ Appointment confirmed!</p>
                </div>
                <table style="width:100%%;border-collapse:collapse;">
                  <tr><td style="padding:10px 0;border-bottom:1px solid #e2e8f0;color:#64748b;font-size:13px;width:40%%;">Provider</td>
                      <td style="padding:10px 0;border-bottom:1px solid #e2e8f0;font-weight:600;color:#0f172a;">%s</td></tr>
                  <tr><td style="padding:10px 0;border-bottom:1px solid #e2e8f0;color:#64748b;font-size:13px;">Date &amp; Time</td>
                      <td style="padding:10px 0;border-bottom:1px solid #e2e8f0;font-weight:600;color:#0f172a;">%s</td></tr>
                  <tr><td style="padding:10px 0;border-bottom:1px solid #e2e8f0;color:#64748b;font-size:13px;">Address</td>
                      <td style="padding:10px 0;border-bottom:1px solid #e2e8f0;color:#334155;">%s</td></tr>
                  <tr><td style="padding:10px 0;color:#64748b;font-size:13px;">Booking ID</td>
                      <td style="padding:10px 0;color:#94a3b8;font-size:12px;font-family:monospace;">%s</td></tr>
                </table>
                <div style="margin-top:24px;background:#f1f5f9;border-radius:8px;padding:14px 16px;">
                  <p style="color:#64748b;font-size:13px;margin:0;">Need to cancel or reschedule? Log in to your Schedulink dashboard.</p>
                </div>
              </div>
              <div style="background:#f1f5f9;padding:16px 32px;text-align:center;">
                <p style="color:#94a3b8;font-size:12px;margin:0;">© 2026 Schedulink · GTE Team 1</p>
              </div>
            </div>
            """.formatted(
                provider.getFirmName(),
                slot.getStartAt().format(FMT),
                provider.getAddress(),
                booking.getId());

        sendHtml(to, "Schedulink — Appointment Confirmed", html);
    }

    // ─── Provider Approval ────────────────────────────────────────────────────

    @Async
    public void sendProviderApproval(String to, String firmName, boolean approved, String reason) {
        String subject = approved
                ? "Schedulink — Your registration is approved! 🎉"
                : "Schedulink — Registration update";

        String bodyHtml = approved
                ? """
                  <div style="background:#ecfdf5;border:1px solid #6ee7b7;border-radius:8px;padding:16px;margin-bottom:20px;">
                    <p style="color:#065f46;font-weight:600;margin:0;">✓ Congratulations! Your provider account is now active.</p>
                  </div>
                  <p style="color:#334155;"><strong>%s</strong> has been approved on Schedulink.</p>
                  <p style="color:#334155;">You can now log in and start managing your appointments, staff, and availability.</p>
                  """.formatted(firmName)
                : """
                  <div style="background:#fef2f2;border:1px solid #fca5a5;border-radius:8px;padding:16px;margin-bottom:20px;">
                    <p style="color:#991b1b;font-weight:600;margin:0;">Registration not approved</p>
                  </div>
                  <p style="color:#334155;">Unfortunately, the registration for <strong>%s</strong> was not approved.</p>
                  <p style="color:#334155;"><strong>Reason:</strong> %s</p>
                  <p style="color:#64748b;font-size:13px;">If you believe this is a mistake, please contact our support team.</p>
                  """.formatted(firmName, reason != null ? reason : "Not specified");

        String html = """
            <div style="font-family:'Segoe UI',Arial,sans-serif;max-width:480px;margin:auto;background:#f8f9fa;border-radius:12px;overflow:hidden;">
              <div style="background:#4f46e5;padding:24px 32px;">
                <h1 style="color:#fff;margin:0;font-size:22px;font-weight:700;">Schedulink</h1>
              </div>
              <div style="padding:32px;">
                %s
              </div>
              <div style="background:#f1f5f9;padding:16px 32px;text-align:center;">
                <p style="color:#94a3b8;font-size:12px;margin:0;">© 2026 Schedulink · GTE Team 1</p>
              </div>
            </div>
            """.formatted(bodyHtml);

        sendHtml(to, subject, html);
    }

    // ─── Core send method ─────────────────────────────────────────────────────

    private void sendHtml(String to, String subject, String html) {
        try {
            MimeMessage msg = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(msg, true, "UTF-8");
            helper.setFrom(fromAddress, "Schedulink");
            helper.setTo(to);
            helper.setSubject(subject);
            helper.setText(html, true);
            mailSender.send(msg);
            log.info("Email sent → {} | {}", to, subject);
        } catch (Exception e) {
            // Log the FULL error so you can see exactly what's wrong
            log.error("Email send FAILED → {} | {} | Error: {}", to, subject, e.getMessage(), e);
        }
    }
}