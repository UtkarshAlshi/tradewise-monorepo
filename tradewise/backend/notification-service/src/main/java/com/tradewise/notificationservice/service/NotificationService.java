package com.tradewise.notificationservice.service;

import com.tradewise.notificationservice.dto.NotificationResponse;
import com.tradewise.notificationservice.dto.NotificationSummaryResponse;
import com.tradewise.notificationservice.exception.ResourceNotFoundException;
import com.tradewise.notificationservice.model.Notification;
import com.tradewise.notificationservice.repository.NotificationRepository;
import com.tradewise.notificationservice.repository.StrategyMonitorRepository;
import org.springframework.data.domain.PageRequest;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class NotificationService {

    public static final String USER_QUEUE = "/queue/notifications";

    private final NotificationRepository notificationRepository;
    private final StrategyMonitorRepository monitorRepository;
    private final SimpMessagingTemplate messagingTemplate;

    public NotificationService(NotificationRepository notificationRepository,
                               StrategyMonitorRepository monitorRepository,
                               SimpMessagingTemplate messagingTemplate) {
        this.notificationRepository = notificationRepository;
        this.monitorRepository = monitorRepository;
        this.messagingTemplate = messagingTemplate;
    }

    @Transactional
    public NotificationResponse createAndPush(Notification notification) {
        NotificationResponse saved = NotificationResponse.of(notificationRepository.save(notification));
        // Delivered to every STOMP session whose principal is this user (see UserPrincipalFilter).
        messagingTemplate.convertAndSendToUser(notification.getUserEmail(), USER_QUEUE, saved);
        return saved;
    }

    @Transactional(readOnly = true)
    public List<NotificationResponse> list(String userEmail, int limit) {
        int size = Math.max(1, Math.min(limit, 200));
        return notificationRepository.findByUserEmailOrderByCreatedAtDesc(userEmail, PageRequest.of(0, size))
                .stream().map(NotificationResponse::of).toList();
    }

    @Transactional(readOnly = true)
    public NotificationSummaryResponse summary(String userEmail) {
        return new NotificationSummaryResponse(
                notificationRepository.countByUserEmailAndReadFalse(userEmail),
                monitorRepository.countByUserEmailAndActive(userEmail, true),
                monitorRepository.countByUserEmailAndActive(userEmail, false));
    }

    @Transactional
    public NotificationResponse markRead(Long id, String userEmail) {
        Notification notification = notificationRepository.findByIdAndUserEmail(id, userEmail)
                .orElseThrow(() -> new ResourceNotFoundException("Notification not found"));
        notification.setRead(true);
        return NotificationResponse.of(notification);
    }

    @Transactional
    public int markAllRead(String userEmail) {
        return notificationRepository.markAllRead(userEmail);
    }

    @Transactional
    public void delete(Long id, String userEmail) {
        Notification notification = notificationRepository.findByIdAndUserEmail(id, userEmail)
                .orElseThrow(() -> new ResourceNotFoundException("Notification not found"));
        notificationRepository.delete(notification);
    }
}
