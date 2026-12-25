// P-7.6 – Emir kuralları: alım, satım, ret, blokaj, liste, iptal ve kuyruk, P-8.6 – lig bitince toplu iptal ve kilit, P-9.5 – bekleyen emrin bildirimi, P-11.7 – durum süzgeci
package com.muhammedsabri.unit.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;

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
import com.muhammedsabri.model.OrderType;
import com.muhammedsabri.model.Portfolio;
import com.muhammedsabri.model.Trade;
import com.muhammedsabri.model.User;
import com.muhammedsabri.repository.HoldingRepository;
import com.muhammedsabri.repository.InstrumentRepository;
import com.muhammedsabri.repository.LeagueMemberRepository;
import com.muhammedsabri.repository.LeagueRepository;
import com.muhammedsabri.repository.OrderRepository;
import com.muhammedsabri.repository.PortfolioRepository;
import com.muhammedsabri.repository.TradeRepository;
import com.muhammedsabri.service.IMarketService;
import com.muhammedsabri.service.INotificationService;
import com.muhammedsabri.service.IPortfolioService;
import com.muhammedsabri.service.impl.OrderServiceImpl;

// Repository'ler mock, ama kaydedilenler alanlarda tutulur: art arda emir verilen testler gerçek akış gibi yürür.
@ExtendWith(MockitoExtension.class)
class OrderServiceImplTest {

	private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 21, 10, 0);
	private static final Long USER = 1L;
	private static final Long PORTFOLIO = 10L;
	private static final Long INSTRUMENT = 20L;
	private static final Long LEAGUE = 5L;

	@Mock
	private OrderRepository orderRepository;
	@Mock
	private TradeRepository tradeRepository;
	@Mock
	private HoldingRepository holdingRepository;
	@Mock
	private PortfolioRepository portfolioRepository;
	@Mock
	private InstrumentRepository instrumentRepository;
	@Mock
	private LeagueRepository leagueRepository;
	@Mock
	private LeagueMemberRepository leagueMemberRepository;
	@Mock
	private IPortfolioService portfolioService;
	@Mock
	private IMarketService marketService;
	@Mock
	private INotificationService notificationService;

	private OrderServiceImpl service;

	private Portfolio portfolio;
	private Market market;
	private Instrument instrument;
	private Holding holding;
	private final List<Order> orders = new ArrayList<>();
	private final List<Trade> trades = new ArrayList<>();

	@BeforeEach
	void setUp() {
		ZoneId istanbul = ZoneId.of("Europe/Istanbul");
		// Kayıtlar saniyeye yuvarlanır, saat bu yüzden küsuratlı.
		Clock clock = Clock.fixed(NOW.plusNanos(987_654_321).atZone(istanbul).toInstant(), istanbul);
		service = new OrderServiceImpl(orderRepository, tradeRepository, holdingRepository, portfolioRepository,
				instrumentRepository, leagueRepository, leagueMemberRepository, portfolioService, marketService,
				notificationService, clock);

		User user = new User();
		user.setId(USER);
		portfolio = new Portfolio();
		portfolio.setId(PORTFOLIO);
		portfolio.setUser(user);
		portfolio.setReservedCash(new BigDecimal("0.00"));
		market = market(3L);
		instrument = new Instrument();
		instrument.setId(INSTRUMENT);
		instrument.setSymbol("THYAO");
		instrument.setMarket(market);
		instrument.setActive(true);
		cash("10000.00");
		price("100.0000");

		lenient().when(portfolioService.findOwned(PORTFOLIO, USER)).thenReturn(portfolio);
		lenient().when(instrumentRepository.findById(INSTRUMENT)).thenReturn(Optional.of(instrument));
		lenient().when(holdingRepository.findByPortfolioIdAndInstrumentId(PORTFOLIO, INSTRUMENT))
				.thenAnswer(call -> Optional.ofNullable(holding));
		lenient().when(holdingRepository.save(any())).thenAnswer(call -> holding = call.getArgument(0));
		lenient().doAnswer(call -> holding = null).when(holdingRepository).delete(any());
		lenient().when(orderRepository.save(any())).thenAnswer(call -> {
			orders.add(call.getArgument(0));
			return call.getArgument(0);
		});
		lenient().when(tradeRepository.save(any())).thenAnswer(call -> {
			trades.add(call.getArgument(0));
			return call.getArgument(0);
		});
		marketOpen(true);
	}

	// ---- Alım ----

	@Test
	@DisplayName("FR-TRD-01 nakit 1.000 iken 10 adet @100 alım (gereken 1.002) reddedilir, emir nedeniyle saklanır")
	void yetersizBakiye() {
		cash("1000.00");

		assertRejected(OrderSide.BUY, 10, "Yetersiz bakiye: kullanılabilir nakit bu alıma yetmiyor");
		assertThat(portfolio.getCashBalance()).isEqualTo("1000.00");
		assertThat(holding).isNull();
	}

	@Test
	@DisplayName("FR-TRD-01 sınır: 1.002,00 nakit yeter ve 0,00 kalır, 1.001,99 yetmez")
	void bakiyeSiniri() {
		cash("1001.99");
		assertRejected(OrderSide.BUY, 10, "Yetersiz bakiye: kullanılabilir nakit bu alıma yetmiyor");

		cash("1002.00");
		assertThat(buy(10).status()).isEqualTo(OrderStatus.FILLED);
		assertThat(portfolio.getCashBalance()).isEqualTo("0.00");
	}

	@Test
	@DisplayName("FR-TRD-02 10 adet @100 alımda nakit 10.000 → 8.998, 10 adet pozisyon ve işlem kaydı oluşur")
	void alim() {
		DtoOrder order = buy(10);

		assertThat(order.status()).isEqualTo(OrderStatus.FILLED);
		assertThat(order.price()).isEqualTo("100.0000");
		assertThat(order.commission()).isEqualTo("2.00");
		assertThat(order.createdAt()).isEqualTo(NOW);
		assertThat(order.executedAt()).isEqualTo(NOW);
		assertThat(order.rejectReason()).isNull();
		assertThat(order.reservedAmount()).isNull();
		assertThat(order.reservedQuantity()).isNull();
		assertThat(portfolio.getCashBalance()).isEqualTo("8998.00");
		assertThat(portfolio.getReservedCash()).isEqualTo("0.00");
		assertHolding(10, 0, "100.0000");
		assertThat(trades).singleElement().satisfies(trade -> {
			assertThat(trade.getPrice()).isEqualTo("100.0000");
			assertThat(trade.getQuantity()).isEqualTo(10);
			assertThat(trade.getCommission()).isEqualTo("2.00");
			assertThat(trade.getExecutedAt()).isEqualTo(NOW);
			assertThat(trade.getOrder()).isSameAs(orders.getFirst());
		});
	}

	@Test
	@DisplayName("FR-TRD-03 komisyon piyasanın oranıyla hesaplanır: 1.000 TL, oran 0,001 → 1,00")
	void komisyonOrani() {
		market.setCommissionRate(new BigDecimal("0.0010"));

		assertThat(buy(10).commission()).isEqualTo("1.00");
		assertThat(portfolio.getCashBalance()).isEqualTo("8999.00");
	}

	@Test
	@DisplayName("NFR-API-07 tutar ve komisyon 2 haneye yuvarlanır: 3 adet @33,3333 → 100,00 + 0,20")
	void yuvarlama() {
		cash("1000.00");
		price("33.3333");

		assertThat(buy(3).commission()).isEqualTo("0.20");
		assertThat(portfolio.getCashBalance()).isEqualTo("899.80");
	}

	// 1 × 2,4959 × 0,002 = 0,0049918 → 0,00. Yuvarlanmış tutardan (2,50) hesaplansaydı 0,005 → 0,01 olurdu.
	@Test
	@DisplayName("NFR-API-07 komisyon yuvarlanmış tutardan değil, fiyat × adet çarpımından hesaplanır")
	void komisyonTamCarpimdan() {
		cash("10.00");
		price("2.4959");

		assertThat(buy(1).commission()).isEqualTo("0.00");
		assertThat(portfolio.getCashBalance()).isEqualTo("7.50");
	}

	@Test
	@DisplayName("FR-TRD-04 ortalama maliyet adet ağırlıklıdır, komisyon katılmaz: 10 @100 + 10 @120 → 110")
	void ortalamaMaliyet() {
		buy(10);
		price("120.0000");
		buy(10);

		assertHolding(20, 0, "110.0000");
	}

	@Test
	@DisplayName("FR-TRD-04 ortalama 4 haneye yuvarlanır: 1 @100 + 2 @100,01 → 100,0067")
	void ortalamaYuvarlama() {
		buy(1);
		price("100.0100");
		buy(2);

		assertHolding(3, 0, "100.0067");
	}

	@Test
	@DisplayName("FR-TRD-29 tutarı 0,00'a yuvarlanan alım reddedilir, 0,01 kabul edilir, satış engellenmez")
	void enAzTutar() {
		cash("1.00");
		price("0.0040");

		assertRejected(OrderSide.BUY, 1, "İşlem tutarı en az 0,01 TL olmalı");
		buy(2);
		assertThat(portfolio.getCashBalance()).isEqualTo("0.99");
		assertThat(sell(1).status()).isEqualTo(OrderStatus.FILLED);
		assertHolding(1, 0, "0.0040");
	}

	// Çakışma pozisyona dokunmadan önce, flush'ta çıkmalı: yoksa 409 yerine unique kısıt hatası (500) döner.
	@Test
	@DisplayName("FR-TRD-19 portföy, pozisyon yazılmadan önce veritabanına gönderilir")
	void oncePortfoyYazilir() {
		buy(10);

		InOrder order = inOrder(orderRepository, portfolioRepository, holdingRepository, tradeRepository);
		order.verify(orderRepository).save(any());
		order.verify(portfolioRepository).flush();
		order.verify(holdingRepository).save(any());
		order.verify(tradeRepository).save(any());
	}

	// ---- Satış ----

	@Test
	@DisplayName("FR-TRD-05 20 adetten 5'i @130 satılınca nakit 648,70 artar, 15 adet kalır, ortalama değişmez")
	void satis() {
		holding(20, 0, "110.0000");
		price("130.0000");

		DtoOrder order = sell(5);

		assertThat(order.status()).isEqualTo(OrderStatus.FILLED);
		assertThat(order.commission()).isEqualTo("1.30");
		assertThat(portfolio.getCashBalance()).isEqualTo("10648.70");
		assertHolding(15, 0, "110.0000");
	}

	@Test
	@DisplayName("FR-TRD-06 tamamı satılan pozisyon silinir")
	void tamamiSatilir() {
		Holding all = holding(15, 0, "110.0000");

		sell(15);

		verify(holdingRepository).delete(all);
		// Silinirken adet 0 yapılmamış olmalı: veritabanı quantity >= 1 ister.
		assertThat(all.getQuantity()).isEqualTo(15);
	}

	@Test
	@DisplayName("FR-TRD-07 elde olandan fazla satış ve hiç olmayan varlığın satışı reddedilir")
	void fazlaSatis() {
		assertRejected(OrderSide.SELL, 1, "Yetersiz adet: elinizde satılabilir bu kadar adet yok");

		holding(15, 0, "110.0000");
		assertRejected(OrderSide.SELL, 16, "Yetersiz adet: elinizde satılabilir bu kadar adet yok");
		assertHolding(15, 0, "110.0000");
		assertThat(portfolio.getCashBalance()).isEqualTo("10000.00");
	}

	// ---- Kapalı piyasa ----

	@Test
	@DisplayName("FR-TRD-10 / FR-TRD-25 kapalı piyasada alım bekler, 501,00 bloke olur; kalan 499,00 ikinci alıma yetmez")
	void bekleyenAlim() {
		cash("1000.00");
		marketOpen(false);

		DtoOrder order = buy(5);

		assertThat(order.status()).isEqualTo(OrderStatus.PENDING);
		assertThat(order.reservedAmount()).isEqualTo("501.00");
		assertThat(order.reservedQuantity()).isNull();
		assertThat(order.price()).isNull();
		assertThat(order.executedAt()).isNull();
		assertThat(portfolio.getReservedCash()).isEqualTo("501.00");
		assertThat(portfolio.getCashBalance()).isEqualTo("1000.00");
		assertThat(trades).isEmpty();
		assertThat(holding).isNull();

		assertRejected(OrderSide.BUY, 5, "Yetersiz bakiye: kullanılabilir nakit bu alıma yetmiyor");
		assertThat(portfolio.getReservedCash()).isEqualTo("501.00");
	}

	@Test
	@DisplayName("FR-TRD-26 kapalı piyasada satış adedi bloke eder: 10'dan 6 bekler, 5 daha reddedilir, 4 kabul edilir")
	void bekleyenSatis() {
		holding(10, 0, "100.0000");
		marketOpen(false);

		DtoOrder order = sell(6);

		assertThat(order.status()).isEqualTo(OrderStatus.PENDING);
		assertThat(order.reservedQuantity()).isEqualTo(6);
		assertThat(order.reservedAmount()).isNull();
		assertHolding(10, 6, "100.0000");
		assertRejected(OrderSide.SELL, 5, "Yetersiz adet: elinizde satılabilir bu kadar adet yok");
		assertHolding(10, 6, "100.0000");
		assertThat(sell(4).status()).isEqualTo(OrderStatus.PENDING);
		assertHolding(10, 10, "100.0000");
		assertThat(portfolio.getReservedCash()).isEqualTo("0.00");
		assertThat(trades).isEmpty();
	}

	@Test
	@DisplayName("FR-TRD-25 bloke nakit, piyasa açıkken verilen alımda da kullanılamaz")
	void blokeNakitAcikPiyasada() {
		cash("1000.00");
		portfolio.setReservedCash(new BigDecimal("501.00"));

		assertRejected(OrderSide.BUY, 5, "Yetersiz bakiye: kullanılabilir nakit bu alıma yetmiyor");
		assertThat(buy(4).status()).isEqualTo(OrderStatus.FILLED);
		assertThat(portfolio.getCashBalance()).isEqualTo("599.20");
		assertThat(portfolio.getReservedCash()).isEqualTo("501.00");
	}

	// ---- Varlık, piyasa ve lig kuralları ----

	@Test
	@DisplayName("FR-TRD-11 / FR-MKT-07 pasif varlığa ve pasif piyasaya emir verilemez")
	void pasifler() {
		instrument.setActive(false);
		assertRejected(OrderSide.BUY, 1, "Bu varlık pasif, emir verilemez");

		instrument.setActive(true);
		market.setActive(false);
		assertRejected(OrderSide.BUY, 1, "Bu varlığın piyasası pasif, emir verilemez");
	}

	@Test
	@DisplayName("FR-TRD-12 / FR-TRD-16 olmayan varlık 404, başkasının portföyü 403 alır, emir kaydı oluşmaz")
	void kayitBirakmayanHatalar() {
		when(instrumentRepository.findById(99L)).thenReturn(Optional.empty());
		assertThatThrownBy(() -> service.createOrder(USER, request(99L, OrderSide.BUY, 1)))
				.isInstanceOfSatisfying(BaseException.class,
						e -> assertThat(e.getMessageType()).isEqualTo(MessageType.NO_RECORD_EXIST));

		when(portfolioService.findOwned(PORTFOLIO, 2L))
				.thenThrow(new BaseException(new ErrorMessage(MessageType.FORBIDDEN, null)));
		assertThatThrownBy(() -> service.createOrder(2L, request(INSTRUMENT, OrderSide.BUY, 1)))
				.isInstanceOfSatisfying(BaseException.class,
						e -> assertThat(e.getMessageType()).isEqualTo(MessageType.FORBIDDEN));
		verify(orderRepository, never()).save(any());
	}

	@Test
	@DisplayName("FR-TRD-13 / FR-LGE-18 bitiş anında lig biter ve emir reddedilir, bir saniye önce kabul edilir")
	void bitenLig() {
		league(NOW.minusHours(1), NOW);
		assertRejected(OrderSide.BUY, 1, "Lig bitti, emir verilemez");

		league(NOW.minusHours(1), NOW.plusSeconds(1));
		assertThat(buy(1).status()).isEqualTo(OrderStatus.FILLED);
	}

	@Test
	@DisplayName("FR-TRD-13 zamanından önce bitirilen ligde emir reddedilir")
	void erkenBitirilenLig() {
		league(NOW.minusHours(1), NOW.plusHours(1)).setStatus(LeagueStatus.FINISHED);

		assertRejected(OrderSide.BUY, 1, "Lig bitti, emir verilemez");
	}

	@Test
	@DisplayName("FR-TRD-14 başlamamış ligde emir reddedilir, tam başlangıç anında kabul edilir")
	void baslamayanLig() {
		league(NOW.plusSeconds(1), NOW.plusHours(1));
		assertRejected(OrderSide.BUY, 1, "Lig henüz başlamadı, emir verilemez");

		league(NOW, NOW.plusHours(1));
		assertThat(buy(1).status()).isEqualTo(OrderStatus.FILLED);
	}

	@Test
	@DisplayName("FR-TRD-15 ligin izin vermediği piyasada emir reddedilir, kişisel portföyde aynı emir kabul edilir")
	void izinsizPiyasa() {
		League league = league(NOW.minusHours(1), NOW.plusHours(1));
		league.getMarkets().clear();
		league.getMarkets().add(market(4L));
		assertRejected(OrderSide.BUY, 1, "Bu ligde bu piyasada işlem yapılamaz");

		portfolio.setLeague(null);
		assertThat(buy(1).status()).isEqualTo(OrderStatus.FILLED);
	}

	@Test
	@DisplayName("FR-LGE-23 ligden ayrılan üyenin emri reddedilir")
	void ayrilanUye() {
		league(NOW.minusHours(1), NOW.plusHours(1));
		when(leagueMemberRepository.existsByLeagueIdAndUserIdAndLeftAtIsNotNull(LEAGUE, USER)).thenReturn(true);

		assertRejected(OrderSide.BUY, 1, "Bu ligden ayrıldınız, emir verilemez");
	}

	// ---- İptal ----

	@Test
	@DisplayName("FR-TRD-22 / FR-TRD-27 bekleyen alımın iptalinde sadece o emrin blokajı çözülür, nakit değişmez")
	void alimIptali() {
		cash("1000.00");
		marketOpen(false);
		buy(5);
		buy(4);

		DtoOrder order = cancel(orders.getFirst());

		assertThat(order.status()).isEqualTo(OrderStatus.CANCELLED);
		assertThat(order.reservedAmount()).isNull();
		assertThat(orders.getFirst().getReservedAmount()).isEqualTo("501.00");
		// Diğer emrin blokajı (400,00 + 0,80) durur.
		assertThat(portfolio.getReservedCash()).isEqualTo("400.80");
		assertThat(portfolio.getCashBalance()).isEqualTo("1000.00");
	}

	@Test
	@DisplayName("FR-TRD-22 / FR-TRD-27 bekleyen satışın iptalinde sadece o emrin bloke adedi çözülür, adet değişmez")
	void satisIptali() {
		holding(10, 0, "100.0000");
		marketOpen(false);
		sell(6);
		sell(3);

		DtoOrder order = cancel(orders.getFirst());

		assertThat(order.status()).isEqualTo(OrderStatus.CANCELLED);
		assertThat(order.reservedQuantity()).isNull();
		assertHolding(10, 3, "100.0000");
	}

	@ParameterizedTest(name = "{0}")
	@EnumSource(value = OrderStatus.class, names = "PENDING", mode = EnumSource.Mode.EXCLUDE)
	@DisplayName("FR-TRD-23 gerçekleşen, reddedilen ve iptal edilmiş emir iptal edilemez, blokaj değişmez")
	void bekleyenOlmayanIptalEdilemez(OrderStatus status) {
		marketOpen(false);
		buy(5);
		Order order = orders.getFirst();
		order.setStatus(status);

		assertThatThrownBy(() -> cancel(order)).isInstanceOfSatisfying(BaseException.class, e -> {
			assertThat(e.getMessageType()).isEqualTo(MessageType.BUSINESS_RULE);
			assertThat(e).hasMessage("Sadece bekleyen emir iptal edilebilir");
		});
		assertThat(order.getStatus()).isEqualTo(status);
		assertThat(portfolio.getReservedCash()).isEqualTo("501.00");
	}

	@Test
	@DisplayName("FR-TRD-22 / INV-07 olmayan emrin iptali 404, başkasının emrininki 403 alır")
	void iptalSahipligi() {
		marketOpen(false);
		buy(5);
		when(orderRepository.findById(99L)).thenReturn(Optional.empty());
		when(orderRepository.findById(1L)).thenReturn(Optional.of(orders.getFirst()));
		when(portfolioService.findOwned(PORTFOLIO, 2L))
				.thenThrow(new BaseException(new ErrorMessage(MessageType.FORBIDDEN, null)));

		assertThatThrownBy(() -> service.cancel(USER, 99L)).isInstanceOfSatisfying(BaseException.class,
				e -> assertThat(e.getMessageType()).isEqualTo(MessageType.NO_RECORD_EXIST));
		assertThatThrownBy(() -> service.cancel(2L, 1L)).isInstanceOfSatisfying(BaseException.class,
				e -> assertThat(e.getMessageType()).isEqualTo(MessageType.FORBIDDEN));
		assertThat(orders.getFirst().getStatus()).isEqualTo(OrderStatus.PENDING);
		assertThat(portfolio.getReservedCash()).isEqualTo("501.00");
	}

	// ---- Kuyruk: açılışta gerçekleşme ----

	// Emir 100'den verilir, 1.002,00 bloke olur. Ödenen, açılış fiyatının tutarıdır.
	@ParameterizedTest(name = "açılış {0} → nakit {1}")
	@CsvSource({ "102.0000, 8977.96, 2.04", "98.0000, 9018.04, 1.96", "100.0000, 8998.00, 2.00",
			"105.0000, 8947.90, 2.10" })
	@DisplayName("FR-TRD-20 / FR-TRD-27 bekleyen alım açılış fiyatından gerçekleşir: fiyat artsa da düşse de aynı kalsa da")
	void acilistaAlim(String openingPrice, String cash, String commission) {
		marketOpen(false);
		buy(10);
		price(openingPrice);

		open(orders.getFirst());

		assertThat(orders.getFirst().getStatus()).isEqualTo(OrderStatus.FILLED);
		assertThat(portfolio.getCashBalance()).isEqualTo(cash);
		assertThat(portfolio.getReservedCash()).isEqualTo("0.00");
		assertHolding(10, 0, openingPrice);
		assertThat(trades).singleElement().satisfies(trade -> {
			assertThat(trade.getPrice()).isEqualTo(openingPrice);
			assertThat(trade.getCommission()).isEqualTo(commission);
		});
	}

	@ParameterizedTest(name = "açılış {0} → nakit {1}")
	@CsvSource({ "102.0000, 11017.96", "98.0000, 10978.04", "100.0000, 10998.00" })
	@DisplayName("FR-TRD-20 / FR-TRD-26 bekleyen satış açılış fiyatından gerçekleşir, bloke adet çözülür")
	void acilistaSatis(String openingPrice, String cash) {
		holding(15, 0, "100.0000");
		marketOpen(false);
		sell(10);
		price(openingPrice);

		open(orders.getFirst());

		assertThat(orders.getFirst().getStatus()).isEqualTo(OrderStatus.FILLED);
		assertThat(portfolio.getCashBalance()).isEqualTo(cash);
		assertHolding(5, 0, "100.0000");
	}

	@ParameterizedTest(name = "nakit {0}, {1} → {2}")
	@CsvSource({ "1000.00, 99.0000, 101.0000", "1002.00, 100.0000, 102.0000" })
	@DisplayName("FR-TRD-21 açılış fiyatına nakit yetmezse emir REJECTED olur, para geri açılır, hata fırlatılmaz")
	void acilistaBakiyeYetmez(String cash, String price, String openingPrice) {
		cash(cash);
		price(price);
		marketOpen(false);
		buy(10);
		price(openingPrice);

		open(orders.getFirst());

		assertThat(orders.getFirst().getStatus()).isEqualTo(OrderStatus.REJECTED);
		assertThat(orders.getFirst().getRejectReason())
				.isEqualTo("Yetersiz bakiye: kullanılabilir nakit bu alıma yetmiyor");
		assertThat(portfolio.getCashBalance()).isEqualTo(cash);
		assertThat(portfolio.getReservedCash()).isEqualTo("0.00");
		assertThat(holding).isNull();
		assertThat(trades).isEmpty();
	}

	// A 601,20 ister, 1.000 − 400,80 = 599,20 kalmıştır. A'nın parası açılınca B (480,96) gerçekleşir.
	@Test
	@DisplayName("FR-TRD-21 işlenen emir diğer bekleyen emrin blokajını harcayamaz")
	void digerEmrinBlokaji() {
		cash("1000.00");
		marketOpen(false);
		buy(5);
		buy(4);
		Order a = orders.get(0);
		Order b = orders.get(1);
		price("120.0000");

		open(a);
		assertThat(a.getStatus()).isEqualTo(OrderStatus.REJECTED);
		assertThat(portfolio.getReservedCash()).isEqualTo("400.80");

		open(b);
		assertThat(b.getStatus()).isEqualTo(OrderStatus.FILLED);
		assertThat(portfolio.getCashBalance()).isEqualTo("519.04");
		assertThat(portfolio.getReservedCash()).isEqualTo("0.00");
	}

	@Test
	@DisplayName("FR-TRD-27 501,00 bloke edilen alım açılışta 98'den gerçekleşir: nakit 509,02, kayıtta 501,00 kalır")
	void blokajKayittaKalir() {
		cash("1000.00");
		marketOpen(false);
		buy(5);
		price("98.0000");

		open(orders.getFirst());

		assertThat(portfolio.getCashBalance()).isEqualTo("509.02");
		assertThat(portfolio.getReservedCash()).isEqualTo("0.00");
		assertThat(orders.getFirst().getReservedAmount()).isEqualTo("501.00");
		assertThat(DtoOrder.from(orders.getFirst(), trades.getFirst()).reservedAmount()).isNull();
	}

	@Test
	@DisplayName("FR-TRD-20 iptal edilmiş, silinmiş ya da piyasası hâlâ kapalı emir işlenmez")
	void islenmeyenEmirler() {
		marketOpen(false);
		buy(5);
		Order order = orders.getFirst();
		when(orderRepository.findById(1L)).thenReturn(Optional.of(order));
		when(orderRepository.findById(99L)).thenReturn(Optional.empty());

		service.processPendingOrder(1L);
		assertThat(order.getStatus()).isEqualTo(OrderStatus.PENDING);
		assertThat(portfolio.getReservedCash()).isEqualTo("501.00");

		cancel(order);
		open(order);
		service.processPendingOrder(99L);
		assertThat(order.getStatus()).isEqualTo(OrderStatus.CANCELLED);
		assertThat(portfolio.getCashBalance()).isEqualTo("10000.00");
		assertThat(portfolio.getReservedCash()).isEqualTo("0.00");
		assertThat(trades).isEmpty();
	}

	// ---- Bildirim ----

	@Test
	@DisplayName("FR-NTF-06 kuyrukta gerçekleşen alım ve satış, sahibine açılış fiyatıyla ORDER_FILLED bildirimi gönderir")
	void gerceklesenEmrinBildirimi() {
		holding(10, 0, "100.0000");
		marketOpen(false);
		buy(5);
		sell(3);
		price("101.2000");

		open(orders.get(0));
		verify(notificationService).notify(portfolio.getUser(), NotificationType.ORDER_FILLED, "Emriniz gerçekleşti",
				"THYAO: 5 adet alış, 101,20 TL fiyattan");
		open(orders.get(1));
		verify(notificationService).notify(portfolio.getUser(), NotificationType.ORDER_FILLED, "Emriniz gerçekleşti",
				"THYAO: 3 adet satış, 101,20 TL fiyattan");
		verifyNoMoreInteractions(notificationService);
	}

	@Test
	@DisplayName("FR-NTF-06 kuyrukta reddedilen emir, sahibine nedeniyle ORDER_REJECTED bildirimi gönderir")
	void reddedilenEmrinBildirimi() {
		cash("1000.00");
		marketOpen(false);
		buy(5);
		price("200.0000");

		open(orders.getFirst());

		verify(notificationService).notify(portfolio.getUser(), NotificationType.ORDER_REJECTED, "Emriniz reddedildi",
				"THYAO: 5 adet alış. Yetersiz bakiye: kullanılabilir nakit bu alıma yetmiyor");
		verifyNoMoreInteractions(notificationService);
	}

	@Test
	@DisplayName("FR-NTF-06 hemen sonuçlanan, bekleyen, iptal edilen ve kuyrukta işlenmeyen emir bildirim göndermez")
	void bildirimGondermeyenEmirler() {
		buy(1);
		assertRejected(OrderSide.BUY, 1000, "Yetersiz bakiye: kullanılabilir nakit bu alıma yetmiyor");
		marketOpen(false);
		buy(5);
		Order pending = orders.getLast();
		cancel(pending);
		open(pending);

		verifyNoInteractions(notificationService);
	}

	// ---- Lig bitişi ----

	@Test
	@DisplayName("FR-TRD-21 / FR-TRD-24 kuyruk, süresi dolmuş veya erken bitirilmiş ligin emrine dokunmaz")
	void bitenLiginBekleyenEmri() {
		League league = league(NOW.minusHours(1), NOW.plusSeconds(1));
		marketOpen(false);
		buy(5);
		Order order = orders.getFirst();

		league.setEndAt(NOW);
		open(order);
		assertThat(order.getStatus()).isEqualTo(OrderStatus.PENDING);

		league.setEndAt(NOW.plusHours(1));
		league.setStatus(LeagueStatus.FINISHED);
		open(order);
		assertThat(order.getStatus()).isEqualTo(OrderStatus.PENDING);
		assertThat(portfolio.getReservedCash()).isEqualTo("501.00");

		league.setStatus(LeagueStatus.PENDING);
		league.setEndAt(NOW.plusSeconds(1));
		open(order);
		assertThat(order.getStatus()).isEqualTo(OrderStatus.FILLED);
	}

	@Test
	@DisplayName("FR-TRD-24 / FR-TRD-27 toplu iptal alımın nakdini ve satışın adedini çözer, nakit ve adet değişmez")
	void topluIptal() {
		holding(15, 0, "100.0000");
		marketOpen(false);
		buy(5);
		sell(6);
		when(orderRepository.findByPortfolioIdInAndStatus(List.of(PORTFOLIO), OrderStatus.PENDING))
				.thenReturn(List.copyOf(orders));

		service.cancelPendingOrders(List.of(PORTFOLIO));

		assertThat(orders).extracting(Order::getStatus).containsExactly(OrderStatus.CANCELLED, OrderStatus.CANCELLED);
		assertThat(portfolio.getReservedCash()).isEqualTo("0.00");
		assertThat(portfolio.getCashBalance()).isEqualTo("10000.00");
		assertHolding(15, 0, "100.0000");
		assertThat(trades).isEmpty();
	}

	// Sıra ters olsaydı kilit beklerken biten ligin eski hâline göre karar verilirdi.
	@Test
	@DisplayName("FR-TRD-24 / INV-06 lig portföyünde önce lig kilitlenir, portföy ve emir ondan sonra okunur")
	void onceLigKilitlenir() {
		league(NOW.minusHours(1), NOW.plusHours(1));
		when(portfolioRepository.findLeagueId(PORTFOLIO)).thenReturn(Optional.of(LEAGUE));
		when(orderRepository.findLeagueId(1L)).thenReturn(Optional.of(LEAGUE));
		InOrder order = inOrder(leagueRepository, portfolioService, orderRepository);

		marketOpen(false);
		buy(5);
		order.verify(leagueRepository).findByIdForShare(LEAGUE);
		order.verify(portfolioService).findOwned(PORTFOLIO, USER);

		open(orders.getFirst());
		order.verify(leagueRepository).findByIdForShare(LEAGUE);
		order.verify(orderRepository).findById(1L);

		marketOpen(false);
		buy(5);
		cancel(orders.getLast());
		order.verify(leagueRepository, times(2)).findByIdForShare(LEAGUE);
		order.verify(orderRepository).findById(1L);
	}

	@Test
	@DisplayName("FR-TRD-02 kişisel portföyün emri hiçbir ligi kilitlemez")
	void kisiselPortfoydeKilitYok() {
		buy(5);

		verifyNoInteractions(leagueRepository);
	}

	// ---- Liste ----

	@Test
	@DisplayName("FR-TRD-18 listede her emir kendi işleminin fiyatını taşır, işlemi olmayan emirde fiyat boştur")
	void listeIslemleriEslestirir() {
		buy(1);
		price("120.0000");
		buy(2);
		marketOpen(false);
		buy(3);
		for (int i = 0; i < orders.size(); i++) {
			orders.get(i).setId(i + 1L);
		}
		DtoPageIU page = new DtoPageIU(null, null);
		when(orderRepository.search(eq(PORTFOLIO), isNull(), any())).thenReturn(new PageImpl<>(orders));
		// İşlemler emirlerle aynı sırada gelmek zorunda değildir.
		when(tradeRepository.findByOrderIdIn(List.of(1L, 2L, 3L))).thenReturn(trades.reversed());

		assertThat(service.list(USER, new DtoOrderQueryIU(PORTFOLIO, null), page).content())
				.extracting(DtoOrder::id, DtoOrder::price)
				.containsExactly(tuple(1L, new BigDecimal("100.0000")), tuple(2L, new BigDecimal("120.0000")),
						tuple(3L, null));
	}

	// Süzmeyi veritabanı yapar: serviste süzülseydi sadece açılan sayfa süzülür, toplam sayı yanlış olurdu.
	@Test
	@DisplayName("FR-TRD-18 seçilen durum sorguya gider, toplam sayı ve sayfa sayısı süzülmüş listenindir")
	void listeDurumaGoreSuzulur() {
		marketOpen(false);
		buy(3);
		orders.getFirst().setId(1L);
		when(orderRepository.search(eq(PORTFOLIO), eq(OrderStatus.PENDING), any()))
				.thenReturn(new PageImpl<>(orders, PageRequest.of(0, 1), 7));

		DtoPage<DtoOrder> result = service.list(USER, new DtoOrderQueryIU(PORTFOLIO, OrderStatus.PENDING),
				new DtoPageIU(0, 1));

		assertThat(result.content()).extracting(DtoOrder::status).containsExactly(OrderStatus.PENDING);
		assertThat(result.totalElements()).isEqualTo(7);
		assertThat(result.totalPages()).isEqualTo(7);
	}

	// ---- Yardımcılar ----

	// Piyasa açılır ve kuyruk bu emri işler.
	private void open(Order order) {
		marketOpen(true);
		when(orderRepository.findById(1L)).thenReturn(Optional.of(order));
		service.processPendingOrder(1L);
	}

	private DtoOrder cancel(Order order) {
		when(orderRepository.findById(1L)).thenReturn(Optional.of(order));
		return service.cancel(USER, 1L);
	}

	private DtoOrder buy(int quantity) {
		return service.createOrder(USER, request(INSTRUMENT, OrderSide.BUY, quantity));
	}

	private DtoOrder sell(int quantity) {
		return service.createOrder(USER, request(INSTRUMENT, OrderSide.SELL, quantity));
	}

	// Emir REJECTED ve nedeniyle saklanmalı, işlem kaydı oluşmamalı.
	private void assertRejected(OrderSide side, int quantity, String reason) {
		int tradesBefore = trades.size();

		assertThatThrownBy(() -> service.createOrder(USER, request(INSTRUMENT, side, quantity)))
				.isInstanceOfSatisfying(OrderRejectedException.class, e -> {
					assertThat(e.getMessageType()).isEqualTo(MessageType.BUSINESS_RULE);
					assertThat(e).hasMessageContaining(reason);
				});
		Order saved = orders.getLast();
		assertThat(saved.getStatus()).isEqualTo(OrderStatus.REJECTED);
		assertThat(saved.getRejectReason()).isEqualTo(reason);
		assertThat(saved.getQuantity()).isEqualTo(quantity);
		assertThat(saved.getReservedAmount()).isZero();
		assertThat(trades).hasSize(tradesBefore);
	}

	private void assertHolding(int quantity, int reserved, String avgCost) {
		assertThat(holding.getQuantity()).isEqualTo(quantity);
		assertThat(holding.getReservedQuantity()).isEqualTo(reserved);
		assertThat(holding.getAvgCost()).isEqualTo(avgCost);
	}

	private static DtoOrderIU request(Long instrumentId, OrderSide side, int quantity) {
		return new DtoOrderIU(PORTFOLIO, instrumentId, side, OrderType.MARKET, BigDecimal.valueOf(quantity));
	}

	private void cash(String cash) {
		portfolio.setCashBalance(new BigDecimal(cash));
	}

	private void price(String price) {
		instrument.setCurrentPrice(new BigDecimal(price));
	}

	private void marketOpen(boolean open) {
		lenient().when(marketService.isOpen(market)).thenReturn(open);
	}

	private Holding holding(int quantity, int reserved, String avgCost) {
		holding = new Holding();
		holding.setPortfolio(portfolio);
		holding.setInstrument(instrument);
		holding.setQuantity(quantity);
		holding.setReservedQuantity(reserved);
		holding.setAvgCost(new BigDecimal(avgCost));
		return holding;
	}

	// Portföyü, piyasası izinli bir lige bağlar.
	private League league(LocalDateTime startAt, LocalDateTime endAt) {
		League league = new League();
		league.setId(LEAGUE);
		league.setStartAt(startAt);
		league.setEndAt(endAt);
		league.getMarkets().add(market);
		portfolio.setLeague(league);
		return league;
	}

	private static Market market(Long id) {
		Market market = new Market();
		market.setId(id);
		market.setActive(true);
		market.setCommissionRate(new BigDecimal("0.0020"));
		return market;
	}
}
