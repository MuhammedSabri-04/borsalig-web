// P-7.6 – Kuyruk görevi
package com.muhammedsabri.unit.scheduled;

import static org.mockito.Mockito.verify;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.muhammedsabri.scheduled.OrderQueueJob;
import com.muhammedsabri.service.IOrderQueueService;

@ExtendWith(MockitoExtension.class)
class OrderQueueJobTest {

	@Mock
	private IOrderQueueService orderQueueService;
	@InjectMocks
	private OrderQueueJob job;

	@Test
	@DisplayName("FR-TRD-20 görev her çalıştığında kuyruğu işletir")
	void kuyruguIsletir() {
		job.processPending();

		verify(orderQueueService).processPending();
	}
}
