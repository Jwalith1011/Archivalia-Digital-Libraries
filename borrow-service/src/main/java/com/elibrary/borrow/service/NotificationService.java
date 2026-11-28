package com.elibrary.borrow.service;

import com.elibrary.borrow.entity.BorrowRecord;
import com.elibrary.borrow.entity.Notification;
import com.elibrary.borrow.repository.BorrowRepository;
import com.elibrary.borrow.repository.NotificationRepository;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

@Service
public class NotificationService {

    private final NotificationRepository notificationRepository;
    private final BorrowRepository borrowRepository;
    private final BorrowPolicy borrowPolicy;

    public NotificationService(NotificationRepository notificationRepository,
                               BorrowRepository borrowRepository,
                               BorrowPolicy borrowPolicy) {
        this.notificationRepository = notificationRepository;
        this.borrowRepository = borrowRepository;
        this.borrowPolicy = borrowPolicy;
    }

    @Transactional
    public Notification createNotification(Long userId, String type, String title, String message, Long referenceId) {
        Notification notification = new Notification();
        notification.setUserId(userId);
        notification.setType(type);
        notification.setTitle(title);
        notification.setMessage(message);
        notification.setReferenceId(referenceId);
        notification.setRead(false);
        return notificationRepository.save(notification);
    }

    @Transactional
    public boolean createDeduplicatedNotification(Long userId, String type, String title, String message, Long referenceId, String dedupKey) {
        if (dedupKey != null && notificationRepository.existsByDedupKey(dedupKey)) {
            return false;
        }
        Notification notification = new Notification();
        notification.setUserId(userId);
        notification.setType(type);
        notification.setTitle(title);
        notification.setMessage(message);
        notification.setReferenceId(referenceId);
        notification.setDedupKey(dedupKey);
        notification.setRead(false);
        notificationRepository.save(notification);
        return true;
    }

    @Scheduled(cron = "${borrow.notifications.cron:0 15 * * * *}")
    @Transactional
    public int generateDueAndOverdueNotifications() {
        LocalDate today = LocalDate.now();
        LocalDate dueSoonCutoff = today.plusDays(borrowPolicy.getDueSoonDays());
        int created = 0;

        List<BorrowRecord> activeLoans = borrowRepository.findByStatusIn(List.of("BORROWED", "OVERDUE"));
        for (BorrowRecord loan : activeLoans) {
            if (loan.getDueDate().isBefore(today)) {
                String key = "OVERDUE:" + loan.getId() + ":" + loan.getDueDate();
                if (createDeduplicatedNotification(
                        loan.getUserId(),
                        "OVERDUE",
                        "Overdue Loan Notice",
                        "Your loan for '" + loan.getBookTitle() + "' was due on " + loan.getDueDate() + ". Please return it promptly to avoid additional fines.",
                        loan.getId(),
                        key
                )) {
                    created++;
                }
            } else if (!loan.getDueDate().isAfter(dueSoonCutoff)) {
                String key = "DUE_SOON:" + loan.getId() + ":" + loan.getDueDate();
                if (createDeduplicatedNotification(
                        loan.getUserId(),
                        "DUE_SOON",
                        "Upcoming Due Date Reminder",
                        "Your loan for '" + loan.getBookTitle() + "' is due on " + loan.getDueDate() + ".",
                        loan.getId(),
                        key
                )) {
                    created++;
                }
            }
        }
        return created;
    }

    @Transactional
    public Map<String, Object> getUserNotifications(Long userId) {
        generateDueAndOverdueNotificationsForUser(userId);
        List<Notification> items = notificationRepository.findByUserIdOrderByCreatedAtDesc(userId);
        long unreadCount = notificationRepository.countByUserIdAndReadFalse(userId);
        return Map.of(
                "unreadCount", unreadCount,
                "notifications", items
        );
    }

    @Transactional
    public void generateDueAndOverdueNotificationsForUser(Long userId) {
        LocalDate today = LocalDate.now();
        LocalDate dueSoonCutoff = today.plusDays(borrowPolicy.getDueSoonDays());
        List<BorrowRecord> loans = borrowRepository.findByUserIdOrderByBorrowDateDesc(userId);
        for (BorrowRecord loan : loans) {
            if (!"BORROWED".equalsIgnoreCase(loan.getStatus()) && !"OVERDUE".equalsIgnoreCase(loan.getStatus())) {
                continue;
            }
            if (loan.getDueDate().isBefore(today)) {
                String key = "OVERDUE:" + loan.getId() + ":" + loan.getDueDate();
                createDeduplicatedNotification(
                        userId,
                        "OVERDUE",
                        "Overdue Loan Notice",
                        "Your loan for '" + loan.getBookTitle() + "' was due on " + loan.getDueDate() + ". Please return it promptly to avoid additional fines.",
                        loan.getId(),
                        key
                );
            } else if (!loan.getDueDate().isAfter(dueSoonCutoff)) {
                String key = "DUE_SOON:" + loan.getId() + ":" + loan.getDueDate();
                createDeduplicatedNotification(
                        userId,
                        "DUE_SOON",
                        "Upcoming Due Date Reminder",
                        "Your loan for '" + loan.getBookTitle() + "' is due on " + loan.getDueDate() + ".",
                        loan.getId(),
                        key
                );
            }
        }
    }

    @Transactional
    public Notification markAsRead(Long notificationId, Long userId) {
        Notification notification = notificationRepository.findById(notificationId)
                .orElseThrow(() -> new IllegalArgumentException("Notification not found with ID: " + notificationId));
        if (!notification.getUserId().equals(userId)) {
            throw new AccessDeniedException("Access denied: You can only manage your own notifications");
        }
        if (!notification.isRead()) {
            notification.setRead(true);
            return notificationRepository.save(notification);
        }
        return notification;
    }

    @Transactional
    public int markAllAsRead(Long userId) {
        List<Notification> notifications = notificationRepository.findByUserIdOrderByCreatedAtDesc(userId);
        int updated = 0;
        for (Notification n : notifications) {
            if (!n.isRead()) {
                n.setRead(true);
                updated++;
            }
        }
        if (updated > 0) {
            notificationRepository.saveAll(notifications);
        }
        return updated;
    }
}
