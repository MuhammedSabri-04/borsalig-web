// P-4.3 – Sector repository'si
package com.muhammedsabri.repository;

import org.springframework.data.jpa.repository.JpaRepository;

import com.muhammedsabri.model.Sector;

public interface SectorRepository extends JpaRepository<Sector, Long> {
}
