// P-7.6 – Kuyruk: hangi emirler, hangi sırayla
package com.muhammedsabri.unit.service;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.OptimisticLockingFailureException;

import com.muhammedsabri.model.Market;
import com.muhammedsabri.repository.MarketRepository;
import com.muhammedsabri.repository.OrderRepository;
import com.muhammedsabri.service.IMarketService;
import com.muhammedsabri.service.IOrderService;
import com.muhammedsabri.service.impl.OrderQueueServiceImpl;

@ExtendWith(MockitoExtension.class)
class OrderQueueServiceImplTest {

	@Mock
	private MarketRepository marketRepository;
	@Mock
	private OrderRepository orderRepository;
	@Mock
	private IMarketService marketService;
	@Mock
	private IOrderService orderService;
	@InjectMocks
	private OrderQueueServiceImpl service;

	@Test
	@DisplayName("FR-TRD-20 sadece açık piyasaların emirleri verilen sırayla işlenir, biri hata verirse sonraki yine işlenir")
	void siraylaIslenir() {
		markets(market(1L, true), market(2L, false), market(3L, true));
		when(orderRepository.findPendingIds(List.of(1L, 3L))).thenReturn(List.of(30L, 10L, 20L));
		doThrow(new OptimisticLockingFailureException("emir o anda iptal edildi")).when(orderService)
				.processPendingOrder(10L);

		service.processPending();

		InOrder order = inOrder(orderService);
		order.verify(orderService).processPendingOrder(30L);
		order.verify(orderService).processPendingOrder(10L);
		order.verify(orderService).processPendingOrder(20L);
	}

	@Test
	@DisplayName("FR-TRD-20 açık piyasa yoksa emirler hiç sorgulanmaz")
	void acikPiyasaYok() {
		markets(market(2L, false));

		service.processPending();

		verify(orderRepository, never()).findPendingIds(any());
		verifyNoInteractions(orderService);
	}

	private void markets(Market... markets) {
		when(marketRepository.findByActiveTrueOrderById()).thenReturn(List.of(markets));
	}

	private Market market(Long id, boolean open) {
		Market market = new Market();
		market.setId(id);
		when(marketService.isOpen(market)).thenReturn(open);
		return market;
	}
}
