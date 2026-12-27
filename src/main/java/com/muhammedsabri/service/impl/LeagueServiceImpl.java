// P-8.2 – Lig kurma, listeleme, detay, düzenleme ve silme, P-8.3 – katılma, üye çıkarma, ayrılma, P-8.4 – sıralama, P-8.5 – bitiş
package com.muhammedsabri.service.impl;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import org.springframework.core.io.ClassPathResource;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import com.muhammedsabri.dto.DtoLeague;
import com.muhammedsabri.dto.DtoLeagueCreateIU;
import com.muhammedsabri.dto.DtoLeagueJoinIU;
import com.muhammedsabri.dto.DtoLeagueMarket;
import com.muhammedsabri.dto.DtoLeagueMember;
import com.muhammedsabri.dto.DtoLeagueQueryIU;
import com.muhammedsabri.dto.DtoLeagueRank;
import com.muhammedsabri.dto.DtoLeagueSummary;
import com.muhammedsabri.dto.DtoLeagueUpdateIU;
import com.muhammedsabri.dto.DtoPage;
import com.muhammedsabri.dto.DtoPageIU;
import com.muhammedsabri.exception.BaseException;
import com.muhammedsabri.exception.ErrorMessage;
import com.muhammedsabri.exception.FieldValidationException;
import com.muhammedsabri.exception.MessageType;
import com.muhammedsabri.model.League;
import com.muhammedsabri.model.LeagueMember;
import com.muhammedsabri.model.LeagueMemberRole;
import com.muhammedsabri.model.LeagueStatus;
import com.muhammedsabri.model.Market;
import com.muhammedsabri.model.NotificationType;
import com.muhammedsabri.model.Portfolio;
import com.muhammedsabri.model.User;
import com.muhammedsabri.repository.LeagueMemberRepository;
import com.muhammedsabri.repository.LeagueMemberRepository.MemberCount;
import com.muhammedsabri.repository.LeagueRepository;
import com.muhammedsabri.repository.MarketRepository;
import com.muhammedsabri.repository.PortfolioRepository;
import com.muhammedsabri.repository.UserRepository;
import com.muhammedsabri.service.ILeagueService;
import com.muhammedsabri.service.INotificationService;
import com.muhammedsabri.service.IOrderService;
import com.muhammedsabri.service.IPortfolioService;

import lombok.RequiredArgsConstructor;

// Ligi değiştiren her metot önce lig satırını kilitler (LeagueRepository.find...ForUpdate), kurallara ondan sonra bakar.
@Service
@RequiredArgsConstructor
public class LeagueServiceImpl implements ILeagueService {

	private static final Sort NEWEST_FIRST = Sort.by("id").descending();

	// Elle yazılırken karışan 0, O, 1, I ve L yok (FR-LGE-01).
	private static final String CODE_ALPHABET = "ABCDEFGHJKMNPQRSTUVWXYZ23456789";
	private static final int CODE_LENGTH = 8;
	// Random değil SecureRandom: üretilen kodlara bakarak başka bir ligin kodu tahmin edilemesin.
	private static final SecureRandom RANDOM = new SecureRandom();

	// Eşitlikte önce katılan, o da eşitse önce kaydolan öndedir (FR-LGE-12).
	private static final Comparator<RankedMember> BEST_FIRST = Comparator.comparing(RankedMember::totalValue).reversed()
			.thenComparing(ranked -> ranked.member().getJoinedAt()).thenComparing(ranked -> ranked.member().getId());

	private final LeagueRepository leagueRepository;
	private final LeagueMemberRepository leagueMemberRepository;
	private final PortfolioRepository portfolioRepository;
	private final MarketRepository marketRepository;
	private final UserRepository userRepository;
	private final IPortfolioService portfolioService;
	private final IOrderService orderService;
	private final INotificationService notificationService;
	private final Clock clock;

	@Override
	@Transactional
	public DtoLeague create(Long userId, DtoLeagueCreateIU request) {
		User owner = userRepository.getReferenceById(userId);
		League league = new League();
		league.setOwner(owner);
		league.setName(allowedName(request.name()));
		league.setStartingBalance(request.startingBalance().setScale(2));
		league.setInviteCode(newInviteCode());
		setDates(league, request.startAt(), request.endAt());
		setMarkets(league, request.marketCodes());
		leagueRepository.save(league);
		addMember(league, owner, LeagueMemberRole.OWNER);
		return toDto(league, userId);
	}

	// Üye sayıları ve kullanıcının üyelikleri sayfadaki bütün ligler için birer sorguda okunur.
	@Override
	@Transactional(readOnly = true)
	public DtoPage<DtoLeagueSummary> list(Long userId, DtoLeagueQueryIU query, DtoPageIU page) {
		Pageable pageable = page.toPageable(NEWEST_FIRST);
		Page<League> leagues = query.scope().equals("all") ? leagueRepository.findAll(pageable)
				: leagueRepository.findByMember(userId, pageable);
		List<Long> leagueIds = leagues.getContent().stream().map(League::getId).toList();
		Map<Long, Integer> memberCounts = leagueMemberRepository.countMembers(leagueIds).stream()
				.collect(Collectors.toMap(MemberCount::getLeagueId, MemberCount::getMemberCount));
		Map<Long, LeagueMember> memberships = leagueMemberRepository.findByUserIdAndLeagueIdIn(userId, leagueIds).stream()
				.collect(Collectors.toMap(member -> member.getLeague().getId(), Function.identity()));
		LocalDateTime now = now();
		return DtoPage.from(leagues, league -> {
			LeagueMember membership = memberships.get(league.getId());
			return DtoLeagueSummary.from(league, now, memberCounts.getOrDefault(league.getId(), 0),
					membership == null ? null : membership.getLeftAt());
		});
	}

	@Override
	@Transactional(readOnly = true)
	public DtoLeague get(Long userId, Long leagueId) {
		return toDto(leagueRepository.findById(leagueId).orElseThrow(this::leagueNotFound), userId);
	}

	@Override
	@Transactional
	public DtoLeague update(Long userId, Long leagueId, DtoLeagueUpdateIU request) {
		League league = lockOwnPendingLeague(userId, leagueId, "Lig başladı, ayarları değiştirilemez");
		// compareTo: 50000 ile 50000.00 aynı tutardır, equals farklı sayardı.
		if (request.startingBalance() != null && request.startingBalance().compareTo(league.getStartingBalance()) != 0) {
			throw businessRule("Başlangıç bakiyesi lig kurulduktan sonra değiştirilemez");
		}
		league.setName(allowedName(request.name()));
		setDates(league, request.startAt(), request.endAt());
		setMarkets(league, request.marketCodes());
		return toDto(league, userId);
	}

	// Üyelikleri, lig portföylerini ve izinli piyasaları veritabanı ligle birlikte siler (ON DELETE CASCADE).
	// Başlamamış ligde gerçekleşmiş işlem olamaz (FR-TRD-14), yani silinen bir işlem geçmişi yoktur.
	@Override
	@Transactional
	public void delete(Long userId, Long leagueId) {
		leagueRepository.delete(lockOwnPendingLeague(userId, leagueId, "Lig başladı, silinemez"));
	}

	// Aynı anda iki kez katılma ayrıca denetlenmez: ikinci istek lig kilidini bekler, sonra üyeliği görüp 409 alır.
	@Override
	@Transactional
	public DtoLeague join(Long userId, DtoLeagueJoinIU request) {
		// Locale.ROOT: sunucunun dili Türkçe olsa "i" harfi "İ" olurdu.
		League league = leagueRepository.findByInviteCodeForUpdate(request.inviteCode().toUpperCase(Locale.ROOT))
				.orElseThrow(() -> notFound("Bu davet koduyla bir lig bulunamadı"));
		if (findCurrentMember(league.getId(), userId).isPresent()) {
			throw new BaseException(new ErrorMessage(MessageType.CONFLICT, "Zaten bu ligin üyesisiniz"));
		}
		// Süren ligden ayrılmış kişi de buraya düşer: üyelik kaydı durur ama lig başlamıştır (FR-LGE-23).
		if (league.statusAt(now()) != LeagueStatus.PENDING) {
			throw businessRule("Lig başladı, artık katılamazsınız");
		}
		addMember(league, userRepository.getReferenceById(userId), LeagueMemberRole.MEMBER);
		return toDto(league, userId);
	}

	@Override
	@Transactional
	public void removeMember(Long userId, Long leagueId, Long memberUserId) {
		League league = lockOwnPendingLeague(userId, leagueId, "Lig başladı, üye çıkarılamaz");
		if (memberUserId.equals(userId)) {
			throw businessRule("Ligi kuran çıkarılamaz, ligi silebilirsiniz");
		}
		deleteMember(findCurrentMember(leagueId, memberUserId).orElseThrow(() -> notFound("Üye bulunamadı")));
		// Çıkarılan üye eski kodla hemen geri girebilirdi (FR-LGE-09).
		league.setInviteCode(newInviteCode());
	}

	@Override
	@Transactional
	public void leave(Long userId, Long leagueId) {
		League league = leagueRepository.findByIdForUpdate(leagueId).orElseThrow(this::leagueNotFound);
		LeagueMember member = findCurrentMember(leagueId, userId)
				.orElseThrow(() -> notFound("Bu ligin üyesi değilsiniz"));
		if (member.getRole() == LeagueMemberRole.OWNER) {
			throw businessRule("Ligi kuran ayrılamaz, ligi silebilirsiniz");
		}
		switch (league.statusAt(now())) {
			case PENDING -> deleteMember(member);
			case ACTIVE -> {
				member.setLeftAt(now());
				orderService.cancelPendingOrders(List.of(leaguePortfolio(member).getId()));
			}
			case FINISHED -> throw businessRule("Biten ligden ayrılamazsınız");
		}
	}

	// REPEATABLE_READ: bütün sorgular aynı anın kayıtlarını görür. Yoksa nakit okunduktan sonra gerçekleşen bir alım iki
	// kez sayılırdı (eski nakit + yeni pozisyon).
	@Override
	@Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
	public List<DtoLeagueRank> ranking(Long leagueId) {
		League league = leagueRepository.findById(leagueId).orElseThrow(this::leagueNotFound);
		List<RankedMember> ranked = rank(league);
		return IntStream.range(0, ranked.size()).mapToObj(index -> {
			LeagueMember member = ranked.get(index).member();
			BigDecimal totalValue = ranked.get(index).totalValue();
			return new DtoLeagueRank(index + 1, member.getUser().getId(), member.getUser().getDisplayName(), totalValue,
					totalValue.subtract(league.getStartingBalance()), member.getJoinedAt());
		}).toList();
	}

	// Bütün adımlar tek transaction'dadır: biri hata verirse lig bitmemiş sayılır, görev sonraki turda yeniden dener.
	// Lig kilidi sayesinde değerler hesaplanırken araya emir giremez (OrderServiceImpl.lockLeague).
	@Override
	@Transactional
	public void finish(Long leagueId) {
		League league = leagueRepository.findByIdForUpdate(leagueId).orElseThrow(this::leagueNotFound);
		if (league.getStatus() == LeagueStatus.FINISHED) {
			return;
		}
		if (league.statusAt(now()) == LeagueStatus.PENDING) {
			throw businessRule("Başlamamış lig bitirilemez");
		}
		// status'tan önce: rank bitmiş ligde güncel fiyata değil, henüz boş olan finalValue'ya bakardı.
		List<RankedMember> ranked = rank(league);
		// Liste boş olamaz, OWNER ligden ayrılamaz (FR-LGE-24).
		User winner = ranked.getFirst().member().getUser();
		ranked.forEach(each -> each.member().setFinalValue(each.totalValue()));
		league.setStatus(LeagueStatus.FINISHED);
		league.setWinner(winner);
		orderService.cancelPendingOrders(
				portfolioRepository.findByLeagueId(leagueId).stream().map(Portfolio::getId).toList());
		String body = "%s ligi bitti. Kazanan: %s".formatted(league.getName(), winner.getDisplayName());
		ranked.forEach(each -> notificationService.notify(each.member().getUser(), NotificationType.LEAGUE_FINISHED,
				"Lig bitti", body));
	}

	// Kayıtlı status'a bakılır, statusAt'e değil: süresi dolmuş ama henüz bitirilmemiş ligde finalValue boştur.
	private List<RankedMember> rank(League league) {
		boolean finished = league.getStatus() == LeagueStatus.FINISHED;
		Map<Long, BigDecimal> currentValues = finished ? Map.of() : currentValues(league.getId());
		return leagueMemberRepository.findByLeagueIdAndLeftAtIsNullOrderByJoinedAtAscIdAsc(league.getId()).stream()
				.map(member -> new RankedMember(member,
						finished ? member.getFinalValue() : currentValues.get(member.getUser().getId())))
				.sorted(BEST_FIRST).toList();
	}

	// Kullanıcı id'si → lig portföyünün güncel fiyatla toplam değeri.
	private Map<Long, BigDecimal> currentValues(Long leagueId) {
		List<Portfolio> portfolios = portfolioRepository.findByLeagueId(leagueId);
		Map<Long, BigDecimal> totalValues = portfolioService.totalValues(portfolios);
		return portfolios.stream().collect(
				Collectors.toMap(portfolio -> portfolio.getUser().getId(), portfolio -> totalValues.get(portfolio.getId())));
	}

	// OWNER'ın yönetim işlemlerinin ortak denetimi: lig yok 404, OWNER değil 403, lig başlamış 422 (FR-LGE-08, 09, 21).
	private League lockOwnPendingLeague(Long userId, Long leagueId, String startedMessage) {
		League league = leagueRepository.findByIdForUpdate(leagueId).orElseThrow(this::leagueNotFound);
		if (!league.getOwner().getId().equals(userId)) {
			throw new BaseException(new ErrorMessage(MessageType.FORBIDDEN, null));
		}
		if (league.statusAt(now()) != LeagueStatus.PENDING) {
			throw businessRule(startedMessage);
		}
		return league;
	}

	// Lig portföyü sadece burada, kurarken ve katılırken açılır: nakit her zaman ligin başlangıç bakiyesidir (INV-04).
	private void addMember(League league, User user, LeagueMemberRole role) {
		LeagueMember member = new LeagueMember();
		member.setLeague(league);
		member.setUser(user);
		member.setRole(role);
		member.setJoinedAt(now());
		leagueMemberRepository.save(member);

		Portfolio portfolio = new Portfolio();
		portfolio.setUser(user);
		portfolio.setLeague(league);
		portfolio.setCashBalance(league.getStartingBalance());
		portfolio.setStartingBalance(league.getStartingBalance());
		portfolioRepository.save(portfolio);
	}

	// Sadece başlamamış ligde: portföyde gerçekleşmiş işlem yoktur, reddedilen emirleri veritabanı siler.
	private void deleteMember(LeagueMember member) {
		portfolioRepository.delete(leaguePortfolio(member));
		leagueMemberRepository.delete(member);
	}

	private Portfolio leaguePortfolio(LeagueMember member) {
		return portfolioRepository.findByUserIdAndLeagueId(member.getUser().getId(), member.getLeague().getId())
				.orElseThrow();
	}

	// Süren ligden ayrılanın kaydı durur ama artık üye sayılmaz.
	private Optional<LeagueMember> findCurrentMember(Long leagueId, Long userId) {
		return leagueMemberRepository.findByLeagueIdAndUserId(leagueId, userId)
				.filter(member -> member.getLeftAt() == null);
	}

	// Üst sınır olmasa çok uzak bir tarih veritabanına sığmaz ve istek 500 dönerdi (FR-LGE-02).
	private void setDates(League league, LocalDateTime requestedStart, LocalDateTime requestedEnd) {
		LocalDateTime now = now();
		LocalDateTime startAt = requestedStart.truncatedTo(ChronoUnit.SECONDS);
		LocalDateTime endAt = requestedEnd.truncatedTo(ChronoUnit.SECONDS);
		if (!startAt.isAfter(now)) {
			throw new FieldValidationException("startAt", "Başlangıç zamanı gelecekte olmalı");
		}
		if (startAt.isAfter(now.plusYears(1))) {
			throw new FieldValidationException("startAt", "Lig en geç bir yıl içinde başlamalı");
		}
		if (!endAt.isAfter(startAt)) {
			throw new FieldValidationException("endAt", "Bitiş zamanı başlangıçtan sonra olmalı");
		}
		if (endAt.isAfter(startAt.plusYears(1))) {
			throw new FieldValidationException("endAt", "Lig en fazla bir yıl sürebilir");
		}
		league.setStartAt(startAt);
		league.setEndAt(endAt);
	}

	private void setMarkets(League league, List<String> codes) {
		Set<Market> selected = findMarkets(codes, league.getMarkets());
		league.getMarkets().clear();
		league.getMarkets().addAll(selected);
	}

	// Kullanıcının yazdığı kod sorguya gitmez, piyasalar okunup Java'da eşleştirilir (tabloda birkaç satır var).
	// Ligde zaten olan piyasa sonradan pasifleştiyse kalabilir, yoksa OWNER ligin adını bile değiştiremezdi.
	private Set<Market> findMarkets(List<String> codes, Set<Market> current) {
		Map<String, Market> byCode = marketRepository.findAllByOrderById().stream()
				.collect(Collectors.toMap(Market::getCode, Function.identity()));
		Set<Market> selected = new HashSet<>();
		for (String code : codes) {
			Market market = byCode.get(code);
			if (market == null) {
				throw notFound("Seçilen piyasa bulunamadı");
			}
			if (!market.isActive() && !current.contains(market)) {
				throw businessRule("Pasif piyasa lige eklenemez");
			}
			selected.add(market);
		}
		return selected;
	}

	private String newInviteCode() {
		String code;
		do {
			code = RANDOM.ints(CODE_LENGTH, 0, CODE_ALPHABET.length())
					.mapToObj(index -> String.valueOf(CODE_ALPHABET.charAt(index))).collect(Collectors.joining());
		} while (leagueRepository.existsByInviteCode(code));
		return code;
	}

	private DtoLeague toDto(League league, Long userId) {
		LeagueMember membership = leagueMemberRepository.findByLeagueIdAndUserId(league.getId(), userId).orElse(null);
		boolean currentMember = membership != null && membership.getLeftAt() == null;
		List<DtoLeagueMember> members = leagueMemberRepository
				.findByLeagueIdAndLeftAtIsNullOrderByJoinedAtAscIdAsc(league.getId()).stream().map(DtoLeagueMember::from)
				.toList();
		return new DtoLeague(league.getId(), league.getName(), league.statusAt(now()), league.getStartAt(),
				league.getEndAt(), league.getStartingBalance(), currentMember ? league.getInviteCode() : null,
				league.getOwner().getId(), league.getOwner().getDisplayName(),
				league.getMarkets().stream().sorted(Comparator.comparing(Market::getId)).map(DtoLeagueMarket::from).toList(),
				members, members.size(), membership == null ? null : membership.getRole(),
				membership == null ? null : membership.getLeftAt());
	}

	private LocalDateTime now() {
		return LocalDateTime.now(clock).truncatedTo(ChronoUnit.SECONDS);
	}

	private BaseException leagueNotFound() {
		return notFound("Lig bulunamadı");
	}

	// Bu adlar ligi uygulamanın kendisi açmış gibi gösterir.
	private static String allowedName(String name) {
		try {
			List<String> banned = Files.readAllLines(new ClassPathResource("yasakli-lig-adlari.txt").getFile().toPath());
			if (banned.contains(name.toLowerCase(Locale.of("tr")))) {
				throw businessRule("Bu lig adı kullanılamaz");
			}
			return name;
		} catch (IOException e) {
			throw new UncheckedIOException("Yasaklı lig adları okunamadı", e);
		}
	}

	private static BaseException notFound(String message) {
		return new BaseException(new ErrorMessage(MessageType.NO_RECORD_EXIST, message));
	}

	private static BaseException businessRule(String message) {
		return new BaseException(new ErrorMessage(MessageType.BUSINESS_RULE, message));
	}

	private record RankedMember(LeagueMember member, BigDecimal totalValue) {
	}
}
