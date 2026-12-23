// P-7.5 – Bekleyen emir kuyruğu: hangi emirler, hangi sırayla
package com.muhammedsabri.service.impl;

import java.util.List;

import org.springframework.stereotype.Service;

import com.muhammedsabri.model.Market;
import com.muhammedsabri.repository.MarketRepository;
import com.muhammedsabri.repository.OrderRepository;
import com.muhammedsabri.service.IMarketService;
import com.muhammedsabri.service.IOrderQueueService;
import com.muhammedsabri.service.IOrderService;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

// @Transactional bilerek YOK: her emir kendi transaction'ında işlenir (IOrderService.processPendingOrder), birinin
// hatası diğerlerini geri almaz. Ayrı sınıf olması da bu yüzden: aynı sınıf içinden çağrılan metotta @Transactional
// çalışmaz.
@Slf4j
@Service
@RequiredArgsConstructor
public class OrderQueueServiceImpl implements IOrderQueueService {

	private final MarketRepository marketRepository;
	private final OrderRepository orderRepository;
	private final IMarketService marketService;
	private final IOrderService orderService;

	@Override
	public void processPending() {
		List<Long> openMarketIds = marketRepository.findByActiveTrueOrderById().stream().filter(marketService::isOpen)
				.map(Market::getId).toList();
		if (openMarketIds.isEmpty()) {
			return;
		}
		for (Long orderId : orderRepository.findPendingIds(openMarketIds)) {
			try {
				orderService.processPendingOrder(orderId);
			} catch (RuntimeException e) {
				// Emir PENDING kalır ve sonraki turda yeniden denenir. En olası neden zararsızdır: kullanıcı tam o anda
				// emri iptal etmiş ya da aynı portföyle başka bir işlem yapmıştır.
				log.warn("Bekleyen emir işlenemedi, sonraki turda denenecek: {}", orderId, e);
			}
		}
	}
}
