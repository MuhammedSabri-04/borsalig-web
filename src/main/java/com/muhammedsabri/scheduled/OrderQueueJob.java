// P-7.5 – Bekleyen emirleri düzenli aralıkla işleyen görev (FR-TRD-20)
package com.muhammedsabri.scheduled;

import java.util.concurrent.TimeUnit;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import com.muhammedsabri.service.IOrderQueueService;

import lombok.RequiredArgsConstructor;

// test ve ci'da ayar false, bu bean oluşmaz: kuyruğu test kendisi çalıştırır (POST /api/test/orders/process-pending).
// Simülatörün durdurulmuş olmasına bakmaz: fiyatlar sabitken de piyasa açılır ve emirler gerçekleşir.
@Component
@ConditionalOnProperty(name = "order-queue.enabled", havingValue = "true")
@RequiredArgsConstructor
public class OrderQueueJob {

	private final IOrderQueueService orderQueueService;

	@Scheduled(fixedDelayString = "${order-queue.interval-seconds}", timeUnit = TimeUnit.SECONDS)
	public void processPending() {
		orderQueueService.processPending();
	}
}
