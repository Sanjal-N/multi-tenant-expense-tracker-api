package com.expensetracker.service;

import com.expensetracker.dto.common.PageResponse;
import com.expensetracker.dto.notification.NotificationResponse;
import com.expensetracker.entity.Notification;
import com.expensetracker.exception.ResourceNotFoundException;
import com.expensetracker.repository.NotificationRepository;
import com.expensetracker.security.CurrentUserProvider;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class NotificationService {

    private final NotificationRepository notificationRepository;
    private final CurrentUserProvider currentUserProvider;

    @Transactional(readOnly = true)
    public PageResponse<NotificationResponse> findAll(boolean unreadOnly, Pageable pageable) {
        Long userId = currentUserProvider.getCurrentUserId();
        Page<Notification> page = unreadOnly
                ? notificationRepository.findAllByUserIdAndRead(userId, false, pageable)
                : notificationRepository.findAllByUserId(userId, pageable);
        return PageResponse.from(page, NotificationResponse::from);
    }

    @Transactional(readOnly = true)
    public long countUnread() {
        return notificationRepository.countByUserIdAndReadFalse(currentUserProvider.getCurrentUserId());
    }

    @Transactional
    public NotificationResponse markAsRead(Long id) {
        Notification notification = notificationRepository.findByIdAndUserId(id, currentUserProvider.getCurrentUserId())
                .orElseThrow(() -> ResourceNotFoundException.of("Notification", id));
        notification.setRead(true);
        return NotificationResponse.from(notification);
    }

    @Transactional
    public int markAllAsRead() {
        return notificationRepository.markAllAsRead(currentUserProvider.getCurrentUserId());
    }
}
