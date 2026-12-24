// P-8.1 – Bildirim servisi sözleşmesi, P-9.2 – bildirimleri okuma
package com.muhammedsabri.service;

import com.muhammedsabri.dto.DtoNotification;
import com.muhammedsabri.dto.DtoPage;
import com.muhammedsabri.dto.DtoPageIU;
import com.muhammedsabri.dto.DtoUnreadCount;
import com.muhammedsabri.model.NotificationType;
import com.muhammedsabri.model.User;

public interface INotificationService {

	// Okunmamış bir bildirim oluşturur. Çağıranın transaction'ına katılır: iş geri alınırsa bildirim de kalmaz.
	void notify(User user, NotificationType type, String title, String body);

	DtoPage<DtoNotification> list(Long userId, DtoPageIU page);

	DtoNotification markRead(Long userId, Long notificationId);

	void markAllRead(Long userId);

	DtoUnreadCount unreadCount(Long userId);
}
