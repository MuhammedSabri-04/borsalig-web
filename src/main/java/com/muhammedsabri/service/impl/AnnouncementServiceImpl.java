// P-10.1 – Duyuru listesi, yayınlama, düzenleme ve silme
package com.muhammedsabri.service.impl;

import java.time.Clock;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;

import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.muhammedsabri.dto.DtoAnnouncement;
import com.muhammedsabri.dto.DtoAnnouncementIU;
import com.muhammedsabri.dto.DtoPage;
import com.muhammedsabri.dto.DtoPageIU;
import com.muhammedsabri.exception.BaseException;
import com.muhammedsabri.exception.ErrorMessage;
import com.muhammedsabri.exception.MessageType;
import com.muhammedsabri.model.Announcement;
import com.muhammedsabri.repository.AnnouncementRepository;
import com.muhammedsabri.repository.UserRepository;
import com.muhammedsabri.service.IAnnouncementService;

import lombok.RequiredArgsConstructor;

// Sahiplik kontrolü yok: yetkisi olan herkes, başkasının duyurusunu da düzenler ve siler (FR-ANN-03, 04).
@Service
@RequiredArgsConstructor
public class AnnouncementServiceImpl implements IAnnouncementService {

	// Aynı saniyede yayınlanan duyuruların sırasını id belirler.
	private static final Sort NEWEST_FIRST = Sort.by("publishedAt", "id").descending();

	private final AnnouncementRepository announcementRepository;
	private final UserRepository userRepository;
	private final Clock clock;

	@Override
	@Transactional(readOnly = true)
	public DtoPage<DtoAnnouncement> list(DtoPageIU page) {
		return DtoPage.from(announcementRepository.findAll(page.toPageable(NEWEST_FIRST)), DtoAnnouncement::from);
	}

	@Override
	@Transactional
	public DtoAnnouncement create(Long userId, DtoAnnouncementIU request) {
		Announcement announcement = new Announcement();
		announcement.setAuthor(userRepository.getReferenceById(userId));
		announcement.setTitle(request.title());
		announcement.setBody(request.body());
		announcement.setPublishedAt(now());
		announcementRepository.save(announcement);
		return DtoAnnouncement.from(announcement);
	}

	// Yayın zamanı ve yazar değişmez: düzenlenen duyuru listede yerini korur.
	@Override
	@Transactional
	public DtoAnnouncement update(Long announcementId, DtoAnnouncementIU request) {
		Announcement announcement = find(announcementId);
		announcement.setTitle(request.title());
		announcement.setBody(request.body());
		announcement.setUpdatedAt(now());
		return DtoAnnouncement.from(announcement);
	}

	@Override
	@Transactional
	public void delete(Long announcementId) {
		announcementRepository.delete(find(announcementId));
	}

	private Announcement find(Long announcementId) {
		return announcementRepository.findById(announcementId)
				.orElseThrow(() -> new BaseException(new ErrorMessage(MessageType.NO_RECORD_EXIST, "Duyuru bulunamadı")));
	}

	private LocalDateTime now() {
		return LocalDateTime.now(clock).truncatedTo(ChronoUnit.SECONDS);
	}
}
