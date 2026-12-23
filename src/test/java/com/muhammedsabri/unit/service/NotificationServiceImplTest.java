// P-8.6 – Bildirim kaydı
package com.muhammedsabri.unit.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneId;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import com.muhammedsabri.model.Notification;
import com.muhammedsabri.model.NotificationType;
import com.muhammedsabri.model.User;
import com.muhammedsabri.repository.NotificationRepository;
import com.muhammedsabri.service.impl.NotificationServiceImpl;

class NotificationServiceImplTest {

	private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 21, 10, 0);

	@Test
	@DisplayName("FR-NTF-05 bildirim okunmamış olarak ve o anki zamanla (saniyeye yuvarlanmış) kaydedilir")
	void kayit() {
		ZoneId istanbul = ZoneId.of("Europe/Istanbul");
		NotificationRepository repository = mock(NotificationRepository.class);
		User user = new User();

		new NotificationServiceImpl(repository,
				Clock.fixed(NOW.plusNanos(987_654_321).atZone(istanbul).toInstant(), istanbul))
				.notify(user, NotificationType.LEAGUE_FINISHED, "Lig bitti", "Kazanan: Ali");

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
}
