// P-4.3 – PriceAlert repository'si
package com.muhammedsabri.repository;

import org.springframework.data.jpa.repository.JpaRepository;

import com.muhammedsabri.model.PriceAlert;

public interface PriceAlertRepository extends JpaRepository<PriceAlert, Long> {
}
