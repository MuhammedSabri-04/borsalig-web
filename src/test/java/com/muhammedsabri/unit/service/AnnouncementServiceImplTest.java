// P-10.5 – Duyuru kuralları: yazar, zamanlar ve olmayan kayıt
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

import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import com.muhammedsabri.dto.DtoAnnouncement;
import com.muhammedsabri.dto.DtoAnnouncementIU;
import com.muhammedsabri.exception.BaseException;
import com.muhammedsabri.exception.MessageType;
import com.muhammedsabri.model.Announcement;
import com.muhammedsabri.model.User;
import com.muhammedsabri.repository.AnnouncementRepository;
import com.muhammedsabri.repository.UserRepository;
import com.muhammedsabri.service.impl.AnnouncementServiceImpl;

class AnnouncementServiceImplTest {

	private static final ZoneId ISTANBUL = ZoneId.of("Europe/Istanbul");
	private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 21, 10, 0);
	private static final LocalDateTime YESTERDAY = NOW.minusDays(1);

	private final AnnouncementRepository announcementRepository = mock(AnnouncementRepository.class);
	private final UserRepository userRepository = mock(UserRepository.class);
	private final AnnouncementServiceImpl service = new AnnouncementServiceImpl(announcementRepository, userRepository,
			Clock.fixed(NOW.plusNanos(987_654_321).atZone(ISTANBUL).toInstant(), ISTANBUL));

	@Test
	@DisplayName("FR-ANN-02 duyuruyu isteği yapan yayınlar, yayın zamanı saniyeye yuvarlanır, updatedAt boştur")
	void yayinlama() {
		User ayse = author();
		when(userRepository.getReferenceById(1L)).thenReturn(ayse);

		DtoAnnouncement created = service.create(1L, new DtoAnnouncementIU(" Bakım ", " Bu gece\n23:00 "));

		ArgumentCaptor<Announcement> saved = ArgumentCaptor.forClass(Announcement.class);
		verify(announcementRepository).save(saved.capture());
		assertThat(saved.getValue().getAuthor()).isSameAs(ayse);
		assertThat(created).isEqualTo(new DtoAnnouncement(null, "Bakım", "Bu gece\n23:00", "Ayşe Yönetici", NOW, null));
	}

	@Test
	@DisplayName("FR-ANN-03 düzenlenen duyurunun updatedAt'i dolar, yayın zamanı ve yazarı değişmez")
	void duzenleme() {
		Announcement announcement = new Announcement();
		announcement.setId(5L);
		announcement.setAuthor(author());
		announcement.setTitle("Eski başlık");
		announcement.setBody("Eski metin");
		announcement.setPublishedAt(YESTERDAY);
		when(announcementRepository.findById(5L)).thenReturn(Optional.of(announcement));

		DtoAnnouncement updated = service.update(5L, new DtoAnnouncementIU("Yeni başlık", "Yeni metin"));

		assertThat(updated)
				.isEqualTo(new DtoAnnouncement(5L, "Yeni başlık", "Yeni metin", "Ayşe Yönetici", YESTERDAY, NOW));
	}

	@Test
	@DisplayName("FR-ANN-03 / FR-ANN-04 olmayan duyuruyu düzenleme ve silme NO_RECORD_EXIST")
	void olmayanDuyuru() {
		assertNotFound(() -> service.update(99L, new DtoAnnouncementIU("Başlık", "Metin")));
		assertNotFound(() -> service.delete(99L));
		verify(announcementRepository, never()).delete(any());
	}

	private static void assertNotFound(ThrowingCallable action) {
		assertThatThrownBy(action).isInstanceOfSatisfying(BaseException.class, e -> {
			assertThat(e.getMessageType()).isEqualTo(MessageType.NO_RECORD_EXIST);
			assertThat(e).hasMessageContaining("Duyuru bulunamadı");
		});
	}

	private static User author() {
		User user = new User();
		user.setId(1L);
		user.setDisplayName("Ayşe Yönetici");
		return user;
	}
}
