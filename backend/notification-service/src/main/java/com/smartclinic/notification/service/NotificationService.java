package com.smartclinic.notification.service;

import com.smartclinic.common.exception.ApiException;
import com.smartclinic.common.security.CurrentUser;
import com.smartclinic.notification.dto.NotificationsResponse;
import com.smartclinic.notification.entity.Notification;
import com.smartclinic.notification.repository.NotificationRepository;
import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.UUID;

@Service
public class NotificationService {

    private static final Limit LATEST = Limit.of(20);

    private final NotificationRepository repository;

    public NotificationService(NotificationRepository repository) {
        this.repository = repository;
    }

    @Transactional(readOnly = true)
    public NotificationsResponse latest() {
        CurrentUser user = CurrentUser.get();
        return new NotificationsResponse(repository.countUnread(user.userId(), user.role()),
                repository.findLatest(user.userId(), user.role(), LATEST).stream()
                        .map(NotificationsResponse.Item::from).toList());
    }

    @Transactional
    public void markRead(UUID id) {
        CurrentUser user = CurrentUser.get();
        repository.findVisible(id, user.userId(), user.role())
                .orElseThrow(() -> ApiException.notFound("Notification not found"))
                .markRead();
    }
}
