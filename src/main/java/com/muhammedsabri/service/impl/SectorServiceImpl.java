// P-6.2 – Sektör yönetimi
package com.muhammedsabri.service.impl;

import java.util.List;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.muhammedsabri.dto.DtoSector;
import com.muhammedsabri.dto.DtoSectorIU;
import com.muhammedsabri.exception.BaseException;
import com.muhammedsabri.exception.ErrorMessage;
import com.muhammedsabri.exception.MessageType;
import com.muhammedsabri.model.Sector;
import com.muhammedsabri.repository.SectorRepository;
import com.muhammedsabri.service.ISectorService;

import lombok.RequiredArgsConstructor;

// 409 ve 422 kalıbı MarketServiceImpl ile aynıdır.
@Service
@RequiredArgsConstructor
public class SectorServiceImpl implements ISectorService {

	private final SectorRepository sectorRepository;

	@Override
	@Transactional(readOnly = true)
	public List<DtoSector> list() {
		return sectorRepository.findAllByOrderByName().stream().map(DtoSector::from).toList();
	}

	@Override
	@Transactional
	public DtoSector create(DtoSectorIU request) {
		String name = request.name().strip();
		if (sectorRepository.existsByName(name)) {
			throw nameTaken();
		}
		return save(new Sector(), name);
	}

	@Override
	@Transactional
	public DtoSector update(Long id, DtoSectorIU request) {
		Sector sector = find(id);
		String name = request.name().strip();
		if (sectorRepository.existsByNameAndIdNot(name, id)) {
			throw nameTaken();
		}
		return save(sector, name);
	}

	@Override
	@Transactional
	public void delete(Long id) {
		Sector sector = find(id);
		try {
			sectorRepository.delete(sector);
			sectorRepository.flush();
		} catch (DataIntegrityViolationException e) {
			throw new BaseException(new ErrorMessage(MessageType.BUSINESS_RULE, "Varlığı olan sektör silinemez"));
		}
	}

	private DtoSector save(Sector sector, String name) {
		sector.setName(name);
		try {
			sectorRepository.saveAndFlush(sector);
		} catch (DataIntegrityViolationException e) {
			throw nameTaken();
		}
		return DtoSector.from(sector);
	}

	private Sector find(Long id) {
		return sectorRepository.findById(id)
				.orElseThrow(() -> new BaseException(new ErrorMessage(MessageType.NO_RECORD_EXIST, "Sektör bulunamadı")));
	}

	private BaseException nameTaken() {
		return new BaseException(new ErrorMessage(MessageType.CONFLICT, "Bu sektör kayıtlı"));
	}
}
