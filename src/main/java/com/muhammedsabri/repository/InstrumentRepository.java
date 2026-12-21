// P-4.3 – Instrument repository'si
package com.muhammedsabri.repository;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.muhammedsabri.model.Instrument;

public interface InstrumentRepository extends JpaRepository<Instrument, Long> {

	Optional<Instrument> findBySymbol(String symbol);
}
