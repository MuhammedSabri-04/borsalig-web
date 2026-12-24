// P-9.2 – Bildirim listesi, okundu yapma ve okunmamış sayısı
package com.muhammedsabri.controller.impl;

import org.springdoc.core.annotations.ParameterObject;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.muhammedsabri.controller.INotificationController;
import com.muhammedsabri.controller.RestBaseController;
import com.muhammedsabri.controller.RootEntity;
import com.muhammedsabri.dto.DtoNotification;
import com.muhammedsabri.dto.DtoPage;
import com.muhammedsabri.dto.DtoPageIU;
import com.muhammedsabri.dto.DtoUnreadCount;
import com.muhammedsabri.model.User;
import com.muhammedsabri.service.INotificationService;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

// @PreAuthorize yok: giriş yapmış herkes kendi bildirimlerini okur, hangi rolde olduğu fark etmez (FR-NTF-01).
@RestController
@RequestMapping("/api/v1/notifications")
@RequiredArgsConstructor
public class NotificationControllerImpl extends RestBaseController implements INotificationController {

	private final INotificationService notificationService;

	@Override
	@GetMapping
	public RootEntity<DtoPage<DtoNotification>> list(@Valid @ParameterObject DtoPageIU page,
			@AuthenticationPrincipal User currentUser) {
		return ok(notificationService.list(currentUser.getId(), page));
	}

	@Override
	@PutMapping("/{id}/read")
	public RootEntity<DtoNotification> markRead(@PathVariable Long id, @AuthenticationPrincipal User currentUser) {
		return ok(notificationService.markRead(currentUser.getId(), id));
	}

	@Override
	@PutMapping("/read-all")
	public RootEntity<Void> markAllRead(@AuthenticationPrincipal User currentUser) {
		notificationService.markAllRead(currentUser.getId());
		return ok(null);
	}

	@Override
	@GetMapping("/unread-count")
	public RootEntity<DtoUnreadCount> unreadCount(@AuthenticationPrincipal User currentUser) {
		return ok(notificationService.unreadCount(currentUser.getId()));
	}
}
