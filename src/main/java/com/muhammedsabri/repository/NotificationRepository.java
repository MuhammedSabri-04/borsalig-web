// P-4.3 – Notification repository'si
package com.muhammedsabri.repository;

import org.springframework.data.jpa.repository.JpaRepository;

import com.muhammedsabri.model.Notification;

public interface NotificationRepository extends JpaRepository<Notification, Long> {
}
