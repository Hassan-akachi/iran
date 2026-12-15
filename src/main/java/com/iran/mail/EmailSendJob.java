package com.iran.mail;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.iran.jobs.JobHandler;
import com.iran.jobs.Outbox;
import com.iran.mail.MailConfig.MailSettings;
import jakarta.mail.internet.InternetAddress;
import jakarta.mail.internet.MimeMessage;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;

/**
 * Sends one email over SMTP (any provider: Brevo, Resend, Mailgun, Gmail...). Runs as a
 * background job, so a slow or failing provider is retried and never delays a request.
 *
 * One-click unsubscribe headers (RFC 8058) are added because Gmail and Yahoo require them from
 * senders of regular mail, and they show an "Unsubscribe" button next to the sender.
 */
@Component
public class EmailSendJob implements JobHandler {

    public static final String KIND = "email.send";

    private final ObjectProvider<JavaMailSender> sender;
    private final MailSettings settings;
    private final ObjectMapper json;

    public EmailSendJob(ObjectProvider<JavaMailSender> sender, MailSettings settings, ObjectMapper json) {
        this.sender = sender;
        this.settings = settings;
        this.json = json;
    }

    @Override
    public String kind() {
        return KIND;
    }

    /** Queue an email in the caller's transaction. Does nothing while email isn't configured. */
    public static void enqueue(Outbox outbox, MailSettings settings, EmailMessage message) {
        if (settings.enabled()) outbox.enqueue(KIND, message);
    }

    @Override
    public void handle(JsonNode payload) throws Exception {
        if (!settings.enabled()) return; // configured off after it was queued: drop it
        EmailMessage m = json.treeToValue(payload, EmailMessage.class);
        JavaMailSender mail = sender.getObject();
        MimeMessage mime = mail.createMimeMessage();
        MimeMessageHelper h = new MimeMessageHelper(mime, true, StandardCharsets.UTF_8.name());
        h.setFrom(from(settings.from()));
        h.setTo(m.to());
        h.setSubject(m.subject());
        h.setText(m.text(), m.html());
        if (m.unsubscribeUrl() != null) {
            mime.setHeader("List-Unsubscribe", "<" + m.unsubscribeUrl() + ">");
            mime.setHeader("List-Unsubscribe-Post", "List-Unsubscribe=One-Click");
        }
        mail.send(mime);
    }

    /** "Ìran <hello@x.com>" → an address whose name is MIME-encoded as UTF-8 (the Ì needs it). */
    static InternetAddress from(String value) throws java.io.UnsupportedEncodingException, jakarta.mail.internet.AddressException {
        var m = java.util.regex.Pattern.compile("^\\s*(.*?)\\s*<([^>]+)>\\s*$").matcher(value);
        if (m.matches() && !m.group(1).isBlank()) {
            return new InternetAddress(m.group(2).trim(), m.group(1).replace("\"", ""), StandardCharsets.UTF_8.name());
        }
        return new InternetAddress(value.trim());
    }
}
