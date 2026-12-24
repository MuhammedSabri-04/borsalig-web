// P-9.5 – İzleme listesi kuralları: ad çakışması, varlık ekleme ve çıkarma, sahiplik
package com.muhammedsabri.unit.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;

import com.muhammedsabri.dto.DtoWatchlist;
import com.muhammedsabri.dto.DtoWatchlistIU;
import com.muhammedsabri.dto.DtoWatchlistItem;
import com.muhammedsabri.dto.DtoWatchlistItemIU;
import com.muhammedsabri.exception.BaseException;
import com.muhammedsabri.exception.MessageType;
import com.muhammedsabri.model.Instrument;
import com.muhammedsabri.model.User;
import com.muhammedsabri.model.Watchlist;
import com.muhammedsabri.repository.InstrumentRepository;
import com.muhammedsabri.repository.UserRepository;
import com.muhammedsabri.repository.WatchlistRepository;
import com.muhammedsabri.service.impl.WatchlistServiceImpl;

@ExtendWith(MockitoExtension.class)
class WatchlistServiceImplTest {

	private static final Long ALI = 1L;
	private static final Long VELI = 2L;
	private static final Long LIST = 5L;
	private static final Long THYAO = 10L;
	private static final Long ASELS = 11L;

	@Mock
	private WatchlistRepository watchlistRepository;
	@Mock
	private InstrumentRepository instrumentRepository;
	@Mock
	private UserRepository userRepository;

	@InjectMocks
	private WatchlistServiceImpl service;

	private final Instrument thyao = instrument(THYAO, "THYAO", true);
	private final Instrument asels = instrument(ASELS, "ASELS", false);
	private final Watchlist favorites = watchlist(LIST, ALI, "Favoriler", thyao);

	@BeforeEach
	void setUp() {
		lenient().when(watchlistRepository.findByIdForUpdate(LIST)).thenReturn(Optional.of(favorites));
		lenient().when(instrumentRepository.findById(THYAO)).thenReturn(Optional.of(thyao));
		lenient().when(instrumentRepository.findById(ASELS)).thenReturn(Optional.of(asels));
	}

	@Test
	@DisplayName("FR-WCH-01 yeni liste isteği yapan kullanıcıya, verilen adla ve boş olarak kaydedilir")
	void olusturma() {
		User ali = user(ALI);
		when(userRepository.getReferenceById(ALI)).thenReturn(ali);

		DtoWatchlist created = service.create(ALI, new DtoWatchlistIU("  Bankalar "));

		ArgumentCaptor<Watchlist> saved = ArgumentCaptor.forClass(Watchlist.class);
		verify(watchlistRepository).saveAndFlush(saved.capture());
		assertThat(saved.getValue().getUser()).isSameAs(ali);
		assertThat(created.name()).isEqualTo("Bankalar");
		assertThat(created.items()).isEmpty();
	}

	@Test
	@DisplayName("FR-WCH-01 kullanıcının aynı adlı listesi varsa CONFLICT, kayıt yapılmaz")
	void ayniAd() {
		when(watchlistRepository.existsByUserIdAndName(ALI, "Favoriler")).thenReturn(true);

		assertError(() -> service.create(ALI, new DtoWatchlistIU("Favoriler")), MessageType.CONFLICT,
				"Bu adla bir listeniz var");
		verify(watchlistRepository, never()).saveAndFlush(any());
	}

	@Test
	@DisplayName("FR-WCH-01 aynı ad aynı anda iki kez gelirse veritabanının reddi de CONFLICT olur")
	void ayniAdAyniAnda() {
		when(watchlistRepository.saveAndFlush(any())).thenThrow(new DataIntegrityViolationException("uk"));

		assertError(() -> service.create(ALI, new DtoWatchlistIU("Favoriler")), MessageType.CONFLICT,
				"Bu adla bir listeniz var");
	}

	@Test
	@DisplayName("FR-WCH-03 ad değişir, varlıklar kalır; başka listenin adı CONFLICT")
	void adDegistirme() {
		DtoWatchlist renamed = service.rename(ALI, LIST, new DtoWatchlistIU("Takip"));
		assertThat(renamed.name()).isEqualTo("Takip");
		assertThat(renamed.items()).extracting(DtoWatchlistItem::symbol).containsExactly("THYAO");

		when(watchlistRepository.existsByUserIdAndNameAndIdNot(ALI, "Bankalar", LIST)).thenReturn(true);
		assertError(() -> service.rename(ALI, LIST, new DtoWatchlistIU("Bankalar")), MessageType.CONFLICT,
				"Bu adla bir listeniz var");
		assertThat(favorites.getName()).isEqualTo("Takip");
	}

	@Test
	@DisplayName("FR-WCH-02 / FR-WCH-05 eklenen varlık sembol sırasında döner, pasif varlık active false ile eklenir")
	void ekleme() {
		DtoWatchlist updated = service.addItem(ALI, LIST, new DtoWatchlistItemIU(ASELS));

		assertThat(updated.items()).containsExactly(
				new DtoWatchlistItem(ASELS, "ASELS", "ASELS A.Ş.", new BigDecimal("100.0000"), false),
				new DtoWatchlistItem(THYAO, "THYAO", "THYAO A.Ş.", new BigDecimal("100.0000"), true));
	}

	@Test
	@DisplayName("FR-WCH-05 listedeki varlık ikinci kez eklenirse CONFLICT, olmayan varlık NO_RECORD_EXIST")
	void eklenemeyen() {
		assertError(() -> service.addItem(ALI, LIST, new DtoWatchlistItemIU(THYAO)), MessageType.CONFLICT,
				"Bu varlık listede zaten var");
		assertError(() -> service.addItem(ALI, LIST, new DtoWatchlistItemIU(99L)), MessageType.NO_RECORD_EXIST,
				"Varlık bulunamadı");
		assertThat(favorites.getInstruments()).containsExactly(thyao);
	}

	@Test
	@DisplayName("FR-WCH-06 varlık listeden çıkar, listede olmayan varlık NO_RECORD_EXIST")
	void cikarma() {
		assertError(() -> service.removeItem(ALI, LIST, ASELS), MessageType.NO_RECORD_EXIST, "Bu varlık listede yok");
		assertThat(favorites.getInstruments()).containsExactly(thyao);

		service.removeItem(ALI, LIST, THYAO);
		assertThat(favorites.getInstruments()).isEmpty();
	}

	@Test
	@DisplayName("FR-WCH-07 / INV-07 başkasının listesinde dört işlem de FORBIDDEN, liste değişmez")
	void baskasininListesi() {
		for (ThrowingCallable action : actions(VELI, LIST)) {
			assertError(action, MessageType.FORBIDDEN, null);
		}
		assertThat(favorites.getName()).isEqualTo("Favoriler");
		assertThat(favorites.getInstruments()).containsExactly(thyao);
		verify(watchlistRepository, never()).delete(any());
		verify(watchlistRepository, never()).saveAndFlush(any());
	}

	@Test
	@DisplayName("FR-WCH-03 / FR-WCH-04 olmayan listede dört işlem de NO_RECORD_EXIST")
	void olmayanListe() {
		for (ThrowingCallable action : actions(ALI, 99L)) {
			assertError(action, MessageType.NO_RECORD_EXIST, "İzleme listesi bulunamadı");
		}
	}

	private List<ThrowingCallable> actions(Long userId, Long watchlistId) {
		return List.of(() -> service.rename(userId, watchlistId, new DtoWatchlistIU("Yeni")),
				() -> service.delete(userId, watchlistId),
				() -> service.addItem(userId, watchlistId, new DtoWatchlistItemIU(ASELS)),
				() -> service.removeItem(userId, watchlistId, THYAO));
	}

	// message null ise sadece türe bakılır: 403'ün metni MessageType'ın kendi mesajıdır.
	private static void assertError(ThrowingCallable action, MessageType type, String message) {
		assertThatThrownBy(action).isInstanceOfSatisfying(BaseException.class, e -> {
			assertThat(e.getMessageType()).isEqualTo(type);
			if (message != null) {
				assertThat(e.getMessage()).isEqualTo(message);
			}
		});
	}

	private static Watchlist watchlist(Long id, Long userId, String name, Instrument... instruments) {
		Watchlist watchlist = new Watchlist();
		watchlist.setId(id);
		watchlist.setUser(user(userId));
		watchlist.setName(name);
		watchlist.getInstruments().addAll(List.of(instruments));
		return watchlist;
	}

	private static User user(Long id) {
		User user = new User();
		user.setId(id);
		return user;
	}

	private static Instrument instrument(Long id, String symbol, boolean active) {
		Instrument instrument = new Instrument();
		instrument.setId(id);
		instrument.setSymbol(symbol);
		instrument.setName(symbol + " A.Ş.");
		instrument.setCurrentPrice(new BigDecimal("100.0000"));
		instrument.setActive(active);
		return instrument;
	}
}
