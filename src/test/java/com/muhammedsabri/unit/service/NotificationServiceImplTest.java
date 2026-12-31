// P-8.6 – Bildirim kaydı, P-9.5 – okundu yapma ve sahiplik, P-9.7 – silme
package com.muhammedsabri.unit.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Optional;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import com.muhammedsabri.dto.DtoNotification;
import com.muhammedsabri.exception.BaseException;
import com.muhammedsabri.exception.MessageType;
import com.muhammedsabri.model.Notification;
import com.muhammedsabri.model.NotificationType;
import com.muhammedsabri.model.User;
import com.muhammedsabri.repository.NotificationRepository;
import com.muhammedsabri.service.impl.NotificationServiceImpl;

class NotificationServiceImplTest {

	private static final ZoneId ISTANBUL = ZoneId.of("Europe/Istanbul");
	private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 21, 10, 0);
	private static final Long ALI = 1L;
	private static final Long VELI = 2L;

	private final NotificationRepository repository = mock(NotificationRepository.class);
	private final NotificationServiceImpl service = new NotificationServiceImpl(repository,
			Clock.fixed(NOW.plusNanos(987_654_321).atZone(ISTANBUL).toInstant(), ISTANBUL));

	@Test
	@DisplayName("FR-NTF-05 bildirim okunmamış olarak ve o anki zamanla (saniyeye yuvarlanmış) kaydedilir")
	void kayit() {
		User user = user(ALI);

		service.notify(user, NotificationType.LEAGUE_FINISHED, "Lig bitti", "Kazanan: Ali");

		ArgumentCaptor<Notification> saved = ArgumentCaptor.forClass(Notification.class);
		verify(repository).save(saved.capture());
		assertThat(saved.getValue()).satisfies(notification -> {
			assertThat(notification.getUser()).isSameAs(user);
			assertThat(notification.getType()).isEqualTo(NotificationType.LEAGUE_FINISHED);
			assertThat(notification.getTitle()).isEqualTo("Lig bitti");
			assertThat(notification.getBody()).isEqualTo("Kazanan: Ali");
			assertThat(notification.isRead()).isFalse();
			assertThat(notification.getCreatedAt()).isEqualTo(NOW);
		});
	}

	@Test
	@DisplayName("FR-NTF-02 okunmamış bildirim okundu olur, ikinci istek aynı cevabı alır")
	void okundu() {
		Notification notification = saved(5L, ALI);
		DtoNotification expected = new DtoNotification(5L, NotificationType.PRICE_ALERT, "Başlık", "Metin", true, NOW);

		assertThat(service.markRead(ALI, 5L)).isEqualTo(expected);
		assertThat(notification.isRead()).isTrue();
		assertThat(service.markRead(ALI, 5L)).isEqualTo(expected);
	}

	@Test
	@DisplayName("FR-NTF-02 / INV-07 başkasının bildirimi FORBIDDEN ve okunmamış kalır, olmayan NO_RECORD_EXIST")
	void okunamayan() {
		Notification notification = saved(5L, ALI);

		assertThatThrownBy(() -> service.markRead(VELI, 5L)).isInstanceOfSatisfying(BaseException.class,
				e -> assertThat(e.getMessageType()).isEqualTo(MessageType.FORBIDDEN));
		assertThat(notification.isRead()).isFalse();
		assertThatThrownBy(() -> service.markRead(ALI, 99L)).isInstanceOfSatisfying(BaseException.class,
				e -> assertThat(e.getMessageType()).isEqualTo(MessageType.NO_RECORD_EXIST));
	}

	@Test
	@DisplayName("FR-NTF-07 sahibi okunmamış bildirimini de okunmuş bildirimini de siler")
	void silme() {
		Notification unread = saved(5L, ALI);
		Notification read = saved(6L, ALI);
		read.setRead(true);

		service.delete(ALI, 5L);
		verify(repository).delete(unread);
		service.delete(ALI, 6L);
		verify(repository).delete(read);
	}

	@Test
	@DisplayName("FR-NTF-07 / INV-07 başkasının bildirimini silme FORBIDDEN, olmayan NO_RECORD_EXIST; ikisinde de hiçbir şey silinmez")
	void silinemeyen() {
		saved(5L, ALI);

		assertThatThrownBy(() -> service.delete(VELI, 5L)).isInstanceOfSatisfying(BaseException.class,
				e -> assertThat(e.getMessageType()).isEqualTo(MessageType.FORBIDDEN));
		assertThatThrownBy(() -> service.delete(ALI, 99L)).isInstanceOfSatisfying(BaseException.class,
				e -> assertThat(e.getMessageType()).isEqualTo(MessageType.NO_RECORD_EXIST));
		verify(repository, never()).delete(any());
	}

	private Notification saved(Long id, Long ownerId) {
		Notification notification = new Notification();
		notification.setId(id);
		notification.setUser(user(ownerId));
		notification.setType(NotificationType.PRICE_ALERT);
		notification.setTitle("Başlık");
		notification.setBody("Metin");
		notification.setCreatedAt(NOW);
		when(repository.findById(id)).thenReturn(Optional.of(notification));
		return notification;
	}

	private static User user(Long id) {
		User user = new User();
		user.setId(id);
		return user;
	}
}
