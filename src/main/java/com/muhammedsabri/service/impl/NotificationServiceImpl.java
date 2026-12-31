// P-8.1 – Bildirim kaydının oluşturulması (FR-NTF-05), P-9.2 – bildirimleri okuma, P-9.7 – silme
package com.muhammedsabri.service.impl;

import java.time.Clock;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;

import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.muhammedsabri.dto.DtoNotification;
import com.muhammedsabri.dto.DtoPage;
import com.muhammedsabri.dto.DtoPageIU;
import com.muhammedsabri.dto.DtoUnreadCount;
import com.muhammedsabri.exception.BaseException;
import com.muhammedsabri.exception.ErrorMessage;
import com.muhammedsabri.exception.MessageType;
import com.muhammedsabri.model.Notification;
import com.muhammedsabri.model.NotificationType;
import com.muhammedsabri.model.User;
import com.muhammedsabri.repository.NotificationRepository;
import com.muhammedsabri.service.INotificationService;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class NotificationServiceImpl implements INotificationService {

	// Aynı saniyede oluşan bildirimlerin sırasını id belirler.
	private static final Sort NEWEST_FIRST = Sort.by("createdAt", "id").descending();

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

	@Override
	@Transactional(readOnly = true)
	public DtoPage<DtoNotification> list(Long userId, DtoPageIU page) {
		return DtoPage.from(notificationRepository.findByUserId(userId, page.toPageable(NEWEST_FIRST)),
				DtoNotification::from);
	}

	// Zaten okunmuş bildirimde de 200 döner: mobil aynı isteği iki kez gönderirse hata görmez.
	@Override
	@Transactional
	public DtoNotification markRead(Long userId, Long notificationId) {
		Notification notification = ownNotification(userId, notificationId);
		notification.setRead(true);
		return DtoNotification.from(notification);
	}

	@Override
	@Transactional
	public void markAllRead(Long userId) {
		notificationRepository.markAllRead(userId);
	}

	@Override
	@Transactional(readOnly = true)
	public DtoUnreadCount unreadCount(Long userId) {
		return new DtoUnreadCount(notificationRepository.countByUserIdAndReadFalse(userId));
	}

	// Okunmamış bildirim de silinir (FR-NTF-07).
	@Override
	@Transactional
	public void delete(Long userId, Long notificationId) {
		notificationRepository.delete(ownNotification(userId, notificationId));
	}

	@Override
	@Transactional
	public void deleteRead(Long userId) {
		notificationRepository.deleteRead(userId);
	}

	private Notification ownNotification(Long userId, Long notificationId) {
		Notification notification = notificationRepository.findById(notificationId)
				.orElseThrow(() -> new BaseException(new ErrorMessage(MessageType.NO_RECORD_EXIST, "Bildirim bulunamadı")));
		if (!notification.getUser().getId().equals(userId)) {
			throw new BaseException(new ErrorMessage(MessageType.FORBIDDEN, null));
		}
		return notification;
	}
}
