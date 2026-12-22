// P-4.3 – Sector repository'si, P-6.2 – listeleme ve ad benzersizliği
package com.muhammedsabri.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import com.muhammedsabri.model.Sector;

public interface SectorRepository extends JpaRepository<Sector, Long> {

	List<Sector> findAllByOrderByName();

	boolean existsByName(String name);

	boolean existsByNameAndIdNot(String name, Long id);
}
