// P-4.3 – Notification repository'si, P-9.2 – bildirim listesi, sayısı ve topluca okundu yapma, P-9.7 – topluca silme
package com.muhammedsabri.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import com.muhammedsabri.model.Notification;

public interface NotificationRepository extends JpaRepository<Notification, Long> {

	Page<Notification> findByUserId(Long userId, Pageable pageable);

	long countByUserIdAndReadFalse(Long userId);

	// Bildirimleri tek tek okuyup değiştirmek yerine tek UPDATE.
	@Modifying
	@Query("update Notification n set n.read = true where n.user.id = :userId and n.read = false")
	void markAllRead(Long userId);

	@Modifying
	@Query("delete from Notification n where n.user.id = :userId and n.read = true")
	void deleteRead(Long userId);
}
