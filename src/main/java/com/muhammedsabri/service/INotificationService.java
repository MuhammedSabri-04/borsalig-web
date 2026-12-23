// P-8.1 – Bildirim servisi sözleşmesi (okuma metotları Faz 8'de)
package com.muhammedsabri.service;

import com.muhammedsabri.model.NotificationType;
import com.muhammedsabri.model.User;

public interface INotificationService {

	// Okunmamış bir bildirim oluşturur. Çağıranın transaction'ına katılır: iş geri alınırsa bildirim de kalmaz.
	void notify(User user, NotificationType type, String title, String body);
}
