// P-4.3 – Holding repository'si
package com.muhammedsabri.repository;

import org.springframework.data.jpa.repository.JpaRepository;

import com.muhammedsabri.model.Holding;

public interface HoldingRepository extends JpaRepository<Holding, Long> {
}
