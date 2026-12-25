// P-7.3 – Emir servisi: alım, satım, ret ve blokaj, P-7.4 – liste ve iptal, P-7.5 – bekleyen emir, P-8.1 – lig kilidi, P-9.2 – bekleyen emrin bildirimi, P-11.7 – listede durum süzgeci
package com.muhammedsabri.service.impl;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.Collection;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.muhammedsabri.dto.DtoOrder;
import com.muhammedsabri.dto.DtoOrderIU;
import com.muhammedsabri.dto.DtoOrderQueryIU;
import com.muhammedsabri.dto.DtoPage;
import com.muhammedsabri.dto.DtoPageIU;
import com.muhammedsabri.exception.BaseException;
import com.muhammedsabri.exception.ErrorMessage;
import com.muhammedsabri.exception.MessageType;
import com.muhammedsabri.exception.OrderRejectedException;
import com.muhammedsabri.model.Holding;
import com.muhammedsabri.model.Instrument;
import com.muhammedsabri.model.League;
import com.muhammedsabri.model.LeagueStatus;
import com.muhammedsabri.model.Market;
import com.muhammedsabri.model.NotificationType;
import com.muhammedsabri.model.Order;
import com.muhammedsabri.model.OrderSide;
import com.muhammedsabri.model.OrderStatus;
import com.muhammedsabri.model.Portfolio;
import com.muhammedsabri.model.Trade;
import com.muhammedsabri.repository.HoldingRepository;
import com.muhammedsabri.repository.InstrumentRepository;
import com.muhammedsabri.repository.LeagueMemberRepository;
import com.muhammedsabri.repository.LeagueRepository;
import com.muhammedsabri.repository.OrderRepository;
import com.muhammedsabri.repository.PortfolioRepository;
import com.muhammedsabri.repository.TradeRepository;
import com.muhammedsabri.service.IMarketService;
import com.muhammedsabri.service.INotificationService;
import com.muhammedsabri.service.IOrderService;
import com.muhammedsabri.service.IPortfolioService;
import com.muhammedsabri.service.PriceText;

import lombok.RequiredArgsConstructor;

// Nakit, pozisyon, emir ve işlem kaydı tek transaction'da değişir: ortada hata olursa hiçbiri kalmaz (FR-TRD-28).
// Aynı portföye aynı anda gelen iki emirden ikincisi @Version çakışmasıyla 409 alır (FR-TRD-19).
@Service
@RequiredArgsConstructor
public class OrderServiceImpl implements IOrderService {

	// Aynı saniyede verilen emirlerin sırasını id belirler.
	private static final Sort NEWEST_FIRST = Sort.by("createdAt", "id").descending();

	private final OrderRepository orderRepository;
	private final TradeRepository tradeRepository;
	private final HoldingRepository holdingRepository;
	private final PortfolioRepository portfolioRepository;
	private final InstrumentRepository instrumentRepository;
	private final LeagueRepository leagueRepository;
	private final LeagueMemberRepository leagueMemberRepository;
	private final IPortfolioService portfolioService;
	private final IMarketService marketService;
	private final INotificationService notificationService;
	private final Clock clock;

	// noRollbackFor: reddedilen emir kaydı kalsın diye transaction SADECE bu hatada geri alınmaz. BaseException yazılsaydı
	// findOwned'ın 404'ü 500'e dönerdi: içerideki metot transaction'ı çoktan "geri alınacak" diye işaretlemiş olur.
	@Override
	@Transactional(noRollbackFor = OrderRejectedException.class)
	public DtoOrder createOrder(Long userId, DtoOrderIU request) {
		lockLeague(portfolioRepository.findLeagueId(request.portfolioId()));
		Portfolio portfolio = portfolioService.findOwned(request.portfolioId(), userId);
		Instrument instrument = instrumentRepository.findById(request.instrumentId())
				.orElseThrow(() -> new BaseException(new ErrorMessage(MessageType.NO_RECORD_EXIST, "Varlık bulunamadı")));
		Order order = newOrder(portfolio, instrument, request);
		Holding holding = findHolding(order);

		// Buraya kadar portföy ve pozisyon değişmedi: ret durumunda commit edilen tek şey REJECTED emirdir.
		String rejectReason = rejectReason(order, holding);
		if (rejectReason != null) {
			reject(order, rejectReason);
			throw new OrderRejectedException(rejectReason);
		}
		if (marketService.isOpen(instrument.getMarket())) {
			return DtoOrder.from(order, fill(order, holding));
		}
		reserve(order, holding);
		return DtoOrder.from(order, null);
	}

	@Override
	@Transactional(readOnly = true)
	public DtoPage<DtoOrder> list(Long userId, DtoOrderQueryIU query, DtoPageIU page) {
		portfolioService.findOwned(query.portfolioId(), userId);
		Page<Order> orders = orderRepository.search(query.portfolioId(), query.status(), page.toPageable(NEWEST_FIRST));
		// Fiyat ve komisyon işlem kaydındadır: sayfadaki emirlerin işlemleri emir başına değil, tek sorguda okunur.
		Map<Long, Trade> trades = tradeRepository.findByOrderIdIn(orders.getContent().stream().map(Order::getId).toList())
				.stream().collect(Collectors.toMap(trade -> trade.getOrder().getId(), Function.identity()));
		return DtoPage.from(orders, order -> DtoOrder.from(order, trades.get(order.getId())));
	}

	@Override
	@Transactional
	public DtoOrder cancel(Long userId, Long orderId) {
		lockLeague(orderRepository.findLeagueId(orderId));
		Order order = orderRepository.findById(orderId)
				.orElseThrow(() -> new BaseException(new ErrorMessage(MessageType.NO_RECORD_EXIST, "Emir bulunamadı")));
		portfolioService.findOwned(order.getPortfolio().getId(), userId);
		if (order.getStatus() != OrderStatus.PENDING) {
			throw new BaseException(new ErrorMessage(MessageType.BUSINESS_RULE, "Sadece bekleyen emir iptal edilebilir"));
		}
		cancelPending(order);
		return DtoOrder.from(order, null);
	}

	@Override
	@Transactional
	public void cancelPendingOrders(Collection<Long> portfolioIds) {
		orderRepository.findByPortfolioIdInAndStatus(portfolioIds, OrderStatus.PENDING).forEach(this::cancelPending);
	}

	// Emrin verildiği andaki fiyat burada hiç kullanılmaz: açılış fiyatı yükselmiş, düşmüş ya da aynı kalmış olabilir,
	// kurallar ve tutarlar baştan hesaplanır. Fiyat, varlık okunurken bir kez alınır: denetlenen ile ödenen aynıdır.
	@Override
	@Transactional
	public void processPendingOrder(Long orderId) {
		lockLeague(orderRepository.findLeagueId(orderId));
		Order order = orderRepository.findById(orderId).orElse(null);
		// Kuyruk listeyi okuduktan sonra kullanıcı iptal etmiş ya da piyasa kapanmış olabilir.
		if (order == null || order.getStatus() != OrderStatus.PENDING
				|| !marketService.isOpen(order.getInstrument().getMarket())) {
			return;
		}
		// Süresi dolmuş ligin emrini lig bitişi iptal eder. Burada reddedilseydi sonuç, hangi görevin önce çalıştığına
		// göre REJECTED ya da CANCELLED olurdu (FR-TRD-21, 24).
		League league = order.getPortfolio().getLeague();
		if (league != null && league.statusAt(now()) == LeagueStatus.FINISHED) {
			return;
		}
		Holding holding = findHolding(order);
		// Önce emrin kendi blokajı çözülür, yoksa kendi ayırdığı para "kullanılamaz" sayılırdı. Diğer bekleyen
		// emirlerin blokajı durur: onların parası harcanmaz.
		releaseReservation(order, holding);
		String rejectReason = rejectReason(order, holding);
		if (rejectReason != null) {
			// Hata fırlatılmaz: karşıda istek yapan kimse yok. Kullanıcı nedeni bildirimde ve emir listesinde görür.
			reject(order, rejectReason);
			notifyOwner(order, NotificationType.ORDER_REJECTED, "Emriniz reddedildi", ". " + rejectReason);
			return;
		}
		Trade trade = fill(order, holding);
		notifyOwner(order, NotificationType.ORDER_FILLED, "Emriniz gerçekleşti",
				", " + PriceText.format(trade.getPrice()) + " TL fiyattan");
	}

	// Sadece kuyruktaki emir için: hemen sonuçlanan emrin sonucu zaten cevapta döner (FR-NTF-06).
	private void notifyOwner(Order order, NotificationType type, String title, String result) {
		String side = order.getSide() == OrderSide.BUY ? "alış" : "satış";
		notificationService.notify(order.getPortfolio().getUser(), type, title,
				order.getInstrument().getSymbol() + ": " + order.getQuantity() + " adet " + side + result);
	}

	// Portföy ve emir bundan SONRA okunur: kilidi beklerken lig bitmiş ya da kullanıcı ayrılmış olabilir. Kilit olmasa
	// lig biterken verilen emir, bitmiş ligde sonsuza kadar PENDING kalabilirdi. Kişisel portföyde kilit yoktur.
	private void lockLeague(Optional<Long> leagueId) {
		leagueId.ifPresent(leagueRepository::findByIdForShare);
	}

	private void cancelPending(Order order) {
		releaseReservation(order, findHolding(order));
		order.setStatus(OrderStatus.CANCELLED);
	}

	private void reject(Order order, String reason) {
		order.setStatus(OrderStatus.REJECTED);
		order.setRejectReason(reason);
		orderRepository.save(order);
	}

	// Emrin varlığından portföyde hiç yoksa null.
	private Holding findHolding(Order order) {
		return holdingRepository
				.findByPortfolioIdAndInstrumentId(order.getPortfolio().getId(), order.getInstrument().getId()).orElse(null);
	}

	private Order newOrder(Portfolio portfolio, Instrument instrument, DtoOrderIU request) {
		Order order = new Order();
		order.setPortfolio(portfolio);
		order.setInstrument(instrument);
		order.setSide(request.side());
		order.setType(request.type());
		order.setQuantity(request.quantity().intValueExact());
		order.setCreatedAt(now());
		return order;
	}

	// Emre engel olan kuralın mesajı, engel yoksa null. Mesaj emirde saklanır ve kullanıcıya olduğu gibi gösterilir.
	private String rejectReason(Order order, Holding holding) {
		Portfolio portfolio = order.getPortfolio();
		Instrument instrument = order.getInstrument();
		if (!instrument.isActive()) {
			return "Bu varlık pasif, emir verilemez";
		}
		if (!instrument.getMarket().isActive()) {
			return "Bu varlığın piyasası pasif, emir verilemez";
		}
		if (portfolio.getLeague() != null) {
			String leagueReason = leagueRejectReason(portfolio, instrument.getMarket());
			if (leagueReason != null) {
				return leagueReason;
			}
		}
		return order.getSide() == OrderSide.BUY ? buyRejectReason(order) : sellRejectReason(order, holding);
	}

	private String leagueRejectReason(Portfolio portfolio, Market market) {
		League league = portfolio.getLeague();
		LeagueStatus status = league.statusAt(now());
		if (status == LeagueStatus.FINISHED) {
			return "Lig bitti, emir verilemez";
		}
		if (status == LeagueStatus.PENDING) {
			return "Lig henüz başlamadı, emir verilemez";
		}
		if (leagueMemberRepository.existsByLeagueIdAndUserIdAndLeftAtIsNotNull(league.getId(),
				portfolio.getUser().getId())) {
			return "Bu ligden ayrıldınız, emir verilemez";
		}
		boolean allowed = league.getMarkets().stream().anyMatch(each -> each.getId().equals(market.getId()));
		return allowed ? null : "Bu ligde bu piyasada işlem yapılamaz";
	}

	private String buyRejectReason(Order order) {
		// Çok düşük fiyatta tutar 0,00'a yuvarlanır ve hisse bedavaya gelirdi (FR-TRD-29).
		if (amount(order).signum() == 0) {
			return "İşlem tutarı en az 0,01 TL olmalı";
		}
		Portfolio portfolio = order.getPortfolio();
		BigDecimal availableCash = portfolio.getCashBalance().subtract(portfolio.getReservedCash());
		return availableCash.compareTo(cost(order)) < 0 ? "Yetersiz bakiye: kullanılabilir nakit bu alıma yetmiyor" : null;
	}

	private String sellRejectReason(Order order, Holding holding) {
		int available = holding == null ? 0 : holding.getQuantity() - holding.getReservedQuantity();
		return available < order.getQuantity() ? "Yetersiz adet: elinizde satılabilir bu kadar adet yok" : null;
	}

	// Kapalı piyasa: işlem yok, sadece alımın tutarı veya satışın adedi ayrılır (FR-TRD-10, 25, 26).
	private void reserve(Order order, Holding holding) {
		order.setStatus(OrderStatus.PENDING);
		if (order.getSide() == OrderSide.BUY) {
			Portfolio portfolio = order.getPortfolio();
			order.setReservedAmount(cost(order));
			portfolio.setReservedCash(portfolio.getReservedCash().add(order.getReservedAmount()));
		} else {
			holding.setReservedQuantity(holding.getReservedQuantity() + order.getQuantity());
		}
		orderRepository.save(order);
	}

	// reserve'in tersi. order.reservedAmount sıfırlanmaz: ne kadar bloke edildiği geçmiş için kayıtta kalır (FR-TRD-27).
	private void releaseReservation(Order order, Holding holding) {
		if (order.getSide() == OrderSide.BUY) {
			Portfolio portfolio = order.getPortfolio();
			portfolio.setReservedCash(portfolio.getReservedCash().subtract(order.getReservedAmount()));
		} else {
			// Bekleyen satış varken pozisyon mutlaka vardır: bloke adet satılamaz, yani kayıt silinmiş olamaz.
			holding.setReservedQuantity(holding.getReservedQuantity() - order.getQuantity());
		}
	}

	private Trade fill(Order order, Holding holding) {
		order.setStatus(OrderStatus.FILLED);
		orderRepository.save(order);
		if (order.getSide() == OrderSide.BUY) {
			buy(order, holding);
		} else {
			sell(order, holding);
		}
		Trade trade = new Trade();
		trade.setOrder(order);
		trade.setPrice(order.getInstrument().getCurrentPrice());
		trade.setQuantity(order.getQuantity());
		trade.setCommission(commission(order));
		trade.setExecutedAt(now());
		return tradeRepository.save(trade);
	}

	private void buy(Order order, Holding holding) {
		changeCash(order.getPortfolio(), cost(order).negate());
		Holding target = holding == null ? newHolding(order) : holding;
		// Ağırlıklı ortalama; komisyon katılmaz (FR-TRD-04). addExact: int sınırı aşılırsa eksiye dönmek yerine hata verir.
		int total = Math.addExact(target.getQuantity(), order.getQuantity());
		BigDecimal oldValue = target.getAvgCost().multiply(BigDecimal.valueOf(target.getQuantity()));
		target.setAvgCost(oldValue.add(exactAmount(order)).divide(BigDecimal.valueOf(total), 4, RoundingMode.HALF_UP));
		target.setQuantity(total);
		holdingRepository.save(target);
	}

	private void sell(Order order, Holding holding) {
		changeCash(order.getPortfolio(), amount(order).subtract(commission(order)));
		if (holding.getQuantity() == order.getQuantity()) {
			// Adet önce 0 yapılmaz: veritabanı quantity >= 1 ister (FR-TRD-06).
			holdingRepository.delete(holding);
		} else {
			holding.setQuantity(holding.getQuantity() - order.getQuantity());
		}
	}

	// flush: portföyün UPDATE'i hemen gider, @Version çakışması pozisyona dokunmadan ÖNCE burada çıkar. Olmasaydı aynı
	// varlığın aynı anda iki ilk alımında ikincisi pozisyonun unique kısıtına takılır, 409 yerine 500 dönerdi.
	private void changeCash(Portfolio portfolio, BigDecimal change) {
		portfolio.setCashBalance(portfolio.getCashBalance().add(change));
		portfolioRepository.flush();
	}

	private Holding newHolding(Order order) {
		Holding holding = new Holding();
		holding.setPortfolio(order.getPortfolio());
		holding.setInstrument(order.getInstrument());
		holding.setAvgCost(BigDecimal.ZERO);
		return holding;
	}

	// Yuvarlama sadece sonuçta yapılır: komisyon, yuvarlanmış tutardan değil tam çarpımdan hesaplanır (NFR-API-07).
	private static BigDecimal exactAmount(Order order) {
		return order.getInstrument().getCurrentPrice().multiply(BigDecimal.valueOf(order.getQuantity()));
	}

	private static BigDecimal amount(Order order) {
		return money(exactAmount(order));
	}

	private static BigDecimal commission(Order order) {
		return money(exactAmount(order).multiply(order.getInstrument().getMarket().getCommissionRate()));
	}

	// Alımda portföyden çıkan toplam para.
	private static BigDecimal cost(Order order) {
		return amount(order).add(commission(order));
	}

	private static BigDecimal money(BigDecimal value) {
		return value.setScale(2, RoundingMode.HALF_UP);
	}

	private LocalDateTime now() {
		return LocalDateTime.now(clock).truncatedTo(ChronoUnit.SECONDS);
	}
}
