// P-4.3 – Announcement repository'si, P-10.1 – yazarıyla listeleme
package com.muhammedsabri.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import com.muhammedsabri.model.Announcement;

public interface AnnouncementRepository extends JpaRepository<Announcement, Long> {

	// Yazarlar duyuru başına değil, aynı sorguda okunur.
	@Override
	@EntityGraph(attributePaths = "author")
	Page<Announcement> findAll(Pageable pageable);
}
