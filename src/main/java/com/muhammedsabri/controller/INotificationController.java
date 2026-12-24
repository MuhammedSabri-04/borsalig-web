// P-9.2 – Bildirim adresleri sözleşmesi
package com.muhammedsabri.controller;

import com.muhammedsabri.dto.DtoNotification;
import com.muhammedsabri.dto.DtoPage;
import com.muhammedsabri.dto.DtoPageIU;
import com.muhammedsabri.dto.DtoUnreadCount;
import com.muhammedsabri.model.User;

public interface INotificationController {

	RootEntity<DtoPage<DtoNotification>> list(DtoPageIU page, User currentUser);

	RootEntity<DtoNotification> markRead(Long id, User currentUser);

	RootEntity<Void> markAllRead(User currentUser);

	RootEntity<DtoUnreadCount> unreadCount(User currentUser);
}
