// P-8.1 – Bildirim kaydının oluşturulması (FR-NTF-05)
package com.muhammedsabri.service.impl;

import java.time.Clock;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.muhammedsabri.model.Notification;
import com.muhammedsabri.model.NotificationType;
import com.muhammedsabri.model.User;
import com.muhammedsabri.repository.NotificationRepository;
import com.muhammedsabri.service.INotificationService;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class NotificationServiceImpl implements INotificationService {

	private final NotificationRepository notificationRepository;
	private final Clock clock;

	@Override
	@Transactional
	public void notify(User user, NotificationType type, String title, String body) {
		Notification notification = new Notification();
		notification.setUser(user);
		notification.setType(type);
		notification.setTitle(title);
		notification.setBody(body);
		notification.setCreatedAt(LocalDateTime.now(clock).truncatedTo(ChronoUnit.SECONDS));
		notificationRepository.save(notification);
	}
}
