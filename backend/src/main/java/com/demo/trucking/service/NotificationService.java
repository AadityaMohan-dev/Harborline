package com.demo.trucking.service;

import com.demo.trucking.dto.NotificationDeliveryDto;
import com.demo.trucking.dto.NotificationPreferenceDto;
import com.demo.trucking.exception.ApiException;
import com.demo.trucking.model.AppUser;
import com.demo.trucking.model.Container;
import com.demo.trucking.model.Milestone;
import com.demo.trucking.model.NotificationOutbox;
import com.demo.trucking.model.NotificationDeliveryStatus;
import com.demo.trucking.model.Role;
import com.demo.trucking.repository.AppUserRepository;
import com.demo.trucking.repository.NotificationOutboxRepository;
import com.demo.trucking.security.AppUserPrincipal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.mail.MailException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class NotificationService {
    private static final int MAX_ATTEMPTS = 5;
    private static final Logger logger = LoggerFactory.getLogger(NotificationService.class);

    private final AppUserRepository users;
    private final NotificationOutboxRepository outbox;
    private final ObjectProvider<JavaMailSender> mailSenders;
    private final boolean smtpEnabled;
    private final String smtpHost;
    private final String smtpFrom;

    public NotificationService(AppUserRepository users, NotificationOutboxRepository outbox,
                               ObjectProvider<JavaMailSender> mailSenders,
                               @Value("${app.notifications.smtp.enabled:false}") boolean smtpEnabled,
                               @Value("${spring.mail.host:}") String smtpHost,
                               @Value("${app.notifications.smtp.from:}") String smtpFrom) {
        this.users = users;
        this.outbox = outbox;
        this.mailSenders = mailSenders;
        this.smtpEnabled = smtpEnabled;
        this.smtpHost = smtpHost;
        this.smtpFrom = smtpFrom;
    }

    @Transactional(readOnly = true)
    public NotificationPreferenceDto preference(AppUserPrincipal principal) {
        AppUser user = requireCustomer(principal);
        return new NotificationPreferenceDto(user.emailEnabled());
    }

    @Transactional
    public NotificationPreferenceDto updatePreference(AppUserPrincipal principal, boolean emailEnabled) {
        AppUser user = requireCustomerForUpdate(principal);
        user.setEmailEnabled(emailEnabled);
        if (!emailEnabled) {
            outbox.findPendingByRecipientForUpdate(user.id()).forEach(NotificationOutbox::markCancelled);
        }
        return new NotificationPreferenceDto(user.emailEnabled());
    }

    @Transactional
    public void enqueueForCustomerScope(Container container, Milestone milestone, Instant etaAt, String note) {
        if (milestone != Milestone.RELEASED && milestone != Milestone.DELAYED
                && milestone != Milestone.IN_TRANSIT) {
            return;
        }
        List<AppUser> recipients = users.findByRoleAndEnabledTrueAndEmailEnabledTrueAndCustomerNameIgnoreCase(
                Role.CUSTOMER_READ_ONLY, container.getCustomerName());
        Instant now = Instant.now();
        for (AppUser recipient : recipients) {
            outbox.save(new NotificationOutbox(UUID.randomUUID().toString(), recipient.id(),
                    recipient.email(), container, milestone, etaAt, note, now));
        }
    }

    @Transactional(readOnly = true)
    public List<NotificationDeliveryDto> deliveries() {
        return outbox.findAllByOrderByCreatedAtDesc().stream()
                .map(item -> new NotificationDeliveryDto(item.id(), item.containerNumber(), item.milestone(),
                        item.status(), item.attempts(), item.createdAt(), item.nextAttemptAt(),
                        item.sentAt(), item.lastError()))
                .toList();
    }

    @Scheduled(fixedDelayString = "${app.notifications.smtp.poll-interval-ms:10000}")
    @Transactional
    public void deliverPending() {
        if (!smtpEnabled) {
            return;
        }
        Instant now = Instant.now();
        List<String> dueIds = outbox.findDueIds(now, PageRequest.of(0, 20));
        if (dueIds.isEmpty()) {
            return;
        }
        if (smtpHost == null || smtpHost.isBlank()) {
            dueIds.stream().map(outbox::findByIdForUpdate).flatMap(java.util.Optional::stream)
                    .filter(item -> item.status() == NotificationDeliveryStatus.PENDING)
                    .forEach(item -> item.markConfigurationFailure("SMTP host is not configured."));
            return;
        }
        if (smtpFrom == null || smtpFrom.isBlank()) {
            dueIds.stream().map(outbox::findByIdForUpdate).flatMap(java.util.Optional::stream)
                    .filter(item -> item.status() == NotificationDeliveryStatus.PENDING)
                    .forEach(item -> item.markConfigurationFailure("SMTP sender address is not configured."));
            return;
        }
        JavaMailSender sender = mailSenders.getIfAvailable();
        if (sender == null) {
            dueIds.stream().map(outbox::findByIdForUpdate).flatMap(java.util.Optional::stream)
                    .filter(item -> item.status() == NotificationDeliveryStatus.PENDING)
                    .forEach(item -> item.markConfigurationFailure("SMTP host is not configured."));
            return;
        }
        for (String id : dueIds) {
            NotificationOutbox snapshot = outbox.findById(id).orElse(null);
            if (snapshot == null) {
                continue;
            }
            AppUser recipient = users.findByIdForUpdate(snapshot.recipientUserId()).orElse(null);
            NotificationOutbox item = outbox.findByIdForUpdate(id).orElse(null);
            if (item == null || item.status() != NotificationDeliveryStatus.PENDING
                    || item.nextAttemptAt() == null || item.nextAttemptAt().isAfter(now)) {
                continue;
            }
            if (recipient == null || !recipient.enabled() || !recipient.emailEnabled()
                    || recipient.role() != Role.CUSTOMER_READ_ONLY
                    || !recipient.email().equalsIgnoreCase(item.recipientEmail())) {
                item.markCancelled();
                continue;
            }
            try {
                SimpleMailMessage message = new SimpleMailMessage();
                message.setFrom(smtpFrom);
                message.setTo(recipient.email());
                message.setSubject("Shipment " + item.shipmentReference() + " update: "
                        + item.milestone().name());
                message.setText(emailBody(item));
                sender.send(message);
                item.markSent(Instant.now());
            } catch (MailException failure) {
                String summary = item.attempts() + 1 >= MAX_ATTEMPTS
                        ? "SMTP delivery failed after maximum attempts."
                        : "SMTP delivery failed; retry scheduled.";
                logger.warn("SMTP delivery failed for notification {} (attempt {})",
                        item.id(), item.attempts() + 1);
                item.markAttemptFailure(Instant.now(), MAX_ATTEMPTS, summary);
            }
        }
    }

    private String emailBody(NotificationOutbox item) {
        return "Shipment: " + item.shipmentReference() + " (" + item.containerNumber() + ")\n"
                + "Milestone: " + item.milestone().name() + "\n"
                + "ETA: " + (item.etaAt() == null ? "Not provided" : item.etaAt()) + "\n"
                + "Note: " + (item.note() == null ? "" : item.note());
    }

    private AppUser requireCustomer(AppUserPrincipal principal) {
        if (principal.role() != Role.CUSTOMER_READ_ONLY) {
            throw new ApiException(HttpStatus.FORBIDDEN, "Customer access required");
        }
        return users.findById(principal.id())
                .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "Authentication required"));
    }

    private AppUser requireCustomerForUpdate(AppUserPrincipal principal) {
        if (principal.role() != Role.CUSTOMER_READ_ONLY) {
            throw new ApiException(HttpStatus.FORBIDDEN, "Customer access required");
        }
        return users.findByIdForUpdate(principal.id())
                .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "Authentication required"));
    }
}
