package com.demo.trucking.service;

import com.demo.trucking.model.Container;
import com.demo.trucking.model.ContainerStatus;
import com.demo.trucking.model.EquipmentType;
import com.demo.trucking.model.Location;
import com.demo.trucking.model.LocationType;
import com.demo.trucking.model.Milestone;
import com.demo.trucking.model.NotificationDeliveryStatus;
import com.demo.trucking.model.NotificationOutbox;
import com.demo.trucking.model.AppUser;
import com.demo.trucking.model.Role;
import com.demo.trucking.repository.AppUserRepository;
import com.demo.trucking.repository.NotificationOutboxRepository;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.support.DefaultListableBeanFactory;
import org.springframework.data.domain.Pageable;
import org.springframework.mail.MailSendException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class NotificationServiceTest {
    @Test
    void smtpFailureSummaryIsSanitizedAndEmailBodyContainsOnlyShipmentFields() {
        AppUserRepository users = mock(AppUserRepository.class);
        NotificationOutboxRepository outbox = mock(NotificationOutboxRepository.class);
        JavaMailSender sender = mock(JavaMailSender.class);
        doThrow(new MailSendException("SMTP auth failed: password=must-not-leak"))
                .when(sender).send(any(SimpleMailMessage.class));

        DefaultListableBeanFactory beanFactory = new DefaultListableBeanFactory();
        beanFactory.registerSingleton("javaMailSender", sender);
        Instant now = Instant.now();
        Container container = new Container("CTR-TEST", "TEST123", "SHIP-TEST", "Test Customer",
                ContainerStatus.IN_TRANSIT, new Location("LOC", "Location", LocationType.PORT),
                now, "DISPATCHER", 1.0, now.plusSeconds(3600), EquipmentType.STANDARD);
        AppUser recipient = customerUser(true);
        NotificationOutbox item = new NotificationOutbox("OUT-TEST", recipient.id(), recipient.email(),
                container, Milestone.DELAYED, now.plusSeconds(3600), "Terminal delay", now);
        when(users.findByIdForUpdate(recipient.id())).thenReturn(Optional.of(recipient));
        when(outbox.findDueIds(any(), any(Pageable.class))).thenReturn(List.of(item.id()));
        when(outbox.findById(item.id())).thenReturn(Optional.of(item));
        when(outbox.findByIdForUpdate(item.id())).thenReturn(Optional.of(item));

        NotificationService service = new NotificationService(users, outbox,
                beanFactory.getBeanProvider(JavaMailSender.class), true, "smtp.example.test",
                "no-reply@example.test");
        service.deliverPending();

        assertEquals(NotificationDeliveryStatus.PENDING, item.status());
        assertEquals(1, item.attempts());
        assertEquals("SMTP delivery failed; retry scheduled.", item.lastError());
        assertFalse(item.lastError().contains("must-not-leak"));
        var message = org.mockito.ArgumentCaptor.forClass(SimpleMailMessage.class);
        verify(sender).send(message.capture());
        assertEquals("customer@example.test", message.getValue().getTo()[0]);
        assertTrue(message.getValue().getText().contains("Shipment: SHIP-TEST (TEST123)"));
        assertTrue(message.getValue().getText().contains("Milestone: DELAYED"));
        assertTrue(message.getValue().getText().contains("Terminal delay"));
        assertFalse(message.getValue().getText().contains("Test Customer"));
        assertFalse(message.getValue().getText().contains("Location"));
    }

    @Test
    void optedOutCustomerDoesNotReceiveQueuedEmail() {
        AppUserRepository users = mock(AppUserRepository.class);
        NotificationOutboxRepository outbox = mock(NotificationOutboxRepository.class);
        JavaMailSender sender = mock(JavaMailSender.class);
        DefaultListableBeanFactory beanFactory = new DefaultListableBeanFactory();
        beanFactory.registerSingleton("javaMailSender", sender);
        Instant now = Instant.now();
        Container container = new Container("CTR-TEST", "TEST123", "SHIP-TEST", "Test Customer",
                ContainerStatus.IN_TRANSIT, new Location("LOC", "Location", LocationType.PORT),
                now, "DISPATCHER", 1.0, now.plusSeconds(3600), EquipmentType.STANDARD);
        AppUser recipient = customerUser(false);
        NotificationOutbox item = new NotificationOutbox("OUT-TEST", recipient.id(), recipient.email(),
                container, Milestone.DELAYED, now.plusSeconds(3600), "Terminal delay", now);
        when(users.findByIdForUpdate(recipient.id())).thenReturn(Optional.of(recipient));
        when(outbox.findDueIds(any(), any(Pageable.class))).thenReturn(List.of(item.id()));
        when(outbox.findById(item.id())).thenReturn(Optional.of(item));
        when(outbox.findByIdForUpdate(item.id())).thenReturn(Optional.of(item));

        NotificationService service = new NotificationService(users, outbox,
                beanFactory.getBeanProvider(JavaMailSender.class), true, "smtp.example.test",
                "no-reply@example.test");
        service.deliverPending();

        assertEquals(NotificationDeliveryStatus.CANCELLED, item.status());
        assertEquals("Recipient is no longer eligible for email notifications.", item.lastError());
        verify(sender, never()).send(any(SimpleMailMessage.class));
    }

    private AppUser customerUser(boolean emailEnabled) {
        AppUser user = new AppUser("user-1", "customer@example.test", "customer@example.test",
                "hash", Role.CUSTOMER_READ_ONLY, null, "Test Customer", true, Instant.now());
        user.setEmailEnabled(emailEnabled);
        return user;
    }
}
