// P-4.3 – Announcement repository'si
package com.muhammedsabri.repository;

import org.springframework.data.jpa.repository.JpaRepository;

import com.muhammedsabri.model.Announcement;

public interface AnnouncementRepository extends JpaRepository<Announcement, Long> {
}
