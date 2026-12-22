// P-4.3 – Instrument repository'si, P-6.3 – fiyat değişikliği için kilitli okuma
package com.muhammedsabri.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

import com.muhammedsabri.model.Instrument;

import jakarta.persistence.LockModeType;

public interface InstrumentRepository extends JpaRepository<Instrument, Long> {

	Optional<Instrument> findBySymbol(String symbol);

	List<Instrument> findByActiveTrueOrderById();

	// Fiyatı, okuduğu fiyattan hesaplayan işlemler (adım ve piyasa olayı) satırları kilitleyerek okur: aynı anda
	// gelen ikinci işlem birincinin commit'ini bekler ve onun yazdığı fiyatın üstüne uygulanır, hiçbiri kaybolmaz.
	// order by i.id iki işlemin satırları aynı sırada kilitlemesini sağlar, birbirlerini karşılıklı beklemezler.
	// null verilen süzgeç uygulanmaz.
	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("""
			select i from Instrument i join fetch i.market m
			where i.active = true and (:marketId is null or m.id = :marketId) and (:sectorId is null or i.sector.id = :sectorId)
			order by i.id""")
	List<Instrument> lockActive(Long marketId, Long sectorId);
}
