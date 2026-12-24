// P-10.1 – Duyuru cevabı
package com.muhammedsabri.dto;

import java.time.LocalDateTime;

import com.muhammedsabri.model.Announcement;

// updatedAt: duyuru hiç düzenlenmediyse null.
public record DtoAnnouncement(Long id, String title, String body, String authorName, LocalDateTime publishedAt,
		LocalDateTime updatedAt) {

	public static DtoAnnouncement from(Announcement announcement) {
		return new DtoAnnouncement(announcement.getId(), announcement.getTitle(), announcement.getBody(),
				announcement.getAuthor().getDisplayName(), announcement.getPublishedAt(), announcement.getUpdatedAt());
	}
}
