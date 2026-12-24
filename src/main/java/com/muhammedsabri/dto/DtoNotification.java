// P-9.2 – Bildirim cevabı
package com.muhammedsabri.dto;

import java.time.LocalDateTime;

import com.muhammedsabri.model.Notification;
import com.muhammedsabri.model.NotificationType;

public record DtoNotification(Long id, NotificationType type, String title, String body, boolean read,
		LocalDateTime createdAt) {

	public static DtoNotification from(Notification notification) {
		return new DtoNotification(notification.getId(), notification.getType(), notification.getTitle(),
				notification.getBody(), notification.isRead(), notification.getCreatedAt());
	}
}
