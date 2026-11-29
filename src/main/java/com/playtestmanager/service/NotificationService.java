package com.playtestmanager.service;

import com.playtestmanager.model.Booking;
import com.playtestmanager.model.PlaytestSession;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

/**
 * Mock notifications: nothing is sent yet, the message is only written to the log.
 * Swapping this for real e-mail later does not touch the services that call it.
 */
@Service
public class NotificationService {

    private static final Logger log = LoggerFactory.getLogger(NotificationService.class);

    public void sendBookingReminder(Booking booking) {
        PlaytestSession session = booking.getSession();
        log.info("[mock notification] To {}: reminder, you booked \"{}\" on {} from {} to {} ({})",
                booking.getTester().getUsername(), session.getPlaytest().getTitle(),
                session.getStartTime().toLocalDate(), session.getStartTime().toLocalTime(),
                session.endTime().toLocalTime(), session.getPlatform());
    }
}
