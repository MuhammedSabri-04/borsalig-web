// P-9.3 – Fiyat alarmı kurma, listeleme ve silme, P-9.4 – tetikleme
package com.muhammedsabri.service.impl;

import java.time.Clock;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.Collection;

import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.muhammedsabri.dto.DtoAlert;
import com.muhammedsabri.dto.DtoAlertIU;
import com.muhammedsabri.dto.DtoPage;
import com.muhammedsabri.dto.DtoPageIU;
import com.muhammedsabri.exception.BaseException;
import com.muhammedsabri.exception.ErrorMessage;
import com.muhammedsabri.exception.MessageType;
import com.muhammedsabri.model.Instrument;
import com.muhammedsabri.model.NotificationType;
import com.muhammedsabri.model.PriceAlert;
import com.muhammedsabri.repository.InstrumentRepository;
import com.muhammedsabri.repository.PriceAlertRepository;
import com.muhammedsabri.repository.UserRepository;
import com.muhammedsabri.service.INotificationService;
import com.muhammedsabri.service.IPriceAlertService;
import com.muhammedsabri.service.PriceText;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class PriceAlertServiceImpl implements IPriceAlertService {

	// Aynı saniyede kurulan alarmların sırasını id belirler.
	private static final Sort NEWEST_FIRST = Sort.by("createdAt", "id").descending();

	private final PriceAlertRepository priceAlertRepository;
	private final InstrumentRepository instrumentRepository;
	private final UserRepository userRepository;
	private final INotificationService notificationService;
	private final Clock clock;

	// Koşul o anda sağlanıyor olsa da alarm burada tetiklenmez, fiyatın bir sonraki değişimini bekler (FR-ALR-05).
	@Override
	@Transactional
	public DtoAlert create(Long userId, DtoAlertIU request) {
		Instrument instrument = instrumentRepository.findById(request.instrumentId())
				.orElseThrow(() -> new BaseException(new ErrorMessage(MessageType.NO_RECORD_EXIST, "Varlık bulunamadı")));
		// Simülatör pasif varlığın fiyatını değiştirmez, alarm hiç çalmazdı (S15).
		if (!instrument.isActive() || !instrument.getMarket().isActive()) {
			throw new BaseException(new ErrorMessage(MessageType.BUSINESS_RULE, "Bu varlık pasif, alarm kurulamaz"));
		}
		PriceAlert alert = new PriceAlert();
		alert.setUser(userRepository.getReferenceById(userId));
		alert.setInstrument(instrument);
		alert.setCondition(request.condition());
		alert.setTargetPrice(request.targetPrice());
		alert.setCreatedAt(now());
		priceAlertRepository.save(alert);
		return DtoAlert.from(alert);
	}

	@Override
	@Transactional(readOnly = true)
	public DtoPage<DtoAlert> list(Long userId, DtoPageIU page) {
		return DtoPage.from(priceAlertRepository.findByUserId(userId, page.toPageable(NEWEST_FIRST)), DtoAlert::from);
	}

	// Tetiklenmiş alarm da silinir, oluşturduğu bildirim kalır.
	@Override
	@Transactional
	public void delete(Long userId, Long alertId) {
		PriceAlert alert = priceAlertRepository.findById(alertId)
				.orElseThrow(() -> new BaseException(new ErrorMessage(MessageType.NO_RECORD_EXIST, "Alarm bulunamadı")));
		if (!alert.getUser().getId().equals(userId)) {
			throw new BaseException(new ErrorMessage(MessageType.FORBIDDEN, null));
		}
		priceAlertRepository.delete(alert);
	}

	// Fiyat değişikliğinin transaction'ına katılır: fiyat, alarm ve bildirim birlikte yazılır ya da hiçbiri yazılmaz.
	// Hibernate, sorgudan önce bekleyen fiyat değişikliğini veritabanına gönderir: sorgu yeni fiyatı görür.
	@Override
	@Transactional
	public void checkAlerts(Collection<Instrument> changed) {
		if (changed.isEmpty()) {
			return;
		}
		priceAlertRepository.lockTriggered(changed.stream().map(Instrument::getId).toList()).forEach(this::trigger);
	}

	private void trigger(PriceAlert alert) {
		alert.setActive(false);
		alert.setTriggeredAt(now());
		Instrument instrument = alert.getInstrument();
		notificationService.notify(alert.getUser(), NotificationType.PRICE_ALERT,
				"Fiyat alarmı: " + instrument.getSymbol(),
				instrument.getSymbol() + " " + PriceText.format(alert.getTargetPrice())
						+ " TL hedefinize ulaştı. Şu anki fiyat: " + PriceText.format(instrument.getCurrentPrice()) + " TL");
	}

	private LocalDateTime now() {
		return LocalDateTime.now(clock).truncatedTo(ChronoUnit.SECONDS);
	}
}
