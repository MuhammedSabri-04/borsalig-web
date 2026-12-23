// P-7.7 – Emir ve portföy integration testlerinin ortak hazırlığı
package com.muhammedsabri.support;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import org.springframework.beans.factory.annotation.Autowired;

import com.muhammedsabri.model.LeagueMemberRole;
import com.muhammedsabri.model.RoleName;
import com.muhammedsabri.repository.PortfolioRepository;
import com.muhammedsabri.repository.UserRepository;

// Lig adresleri Faz 7'de gelir, o zamana kadar lig ve üyelik SQL ile kurulur.
public abstract class TradingIntegrationTest extends AuthIntegrationTest {

	@Autowired
	protected UserRepository userRepository;
	@Autowired
	protected PortfolioRepository portfolioRepository;

	// portfolioId: kayıtta açılan kişisel portföy.
	protected record Investor(String token, Long userId, Long portfolioId) {
	}

	// Kişisel portföyü verilen nakitle başlamış yeni bir yatırımcı.
	protected Investor investor(String cash) throws Exception {
		return account(RoleName.INVESTOR, cash);
	}

	protected Investor account(RoleName role, String cash) throws Exception {
		String email = newEmail();
		String token = register(email);
		Long userId = userRepository.findByEmail(email).orElseThrow().getId();
		Long portfolioId = portfolioRepository.findByUserIdAndLeagueIsNull(userId).orElseThrow().getId();
		jdbcTemplate.update("UPDATE users SET role_id = (SELECT id FROM roles WHERE name = ?) WHERE id = ?", role.name(),
				userId);
		jdbcTemplate.update("UPDATE portfolios SET cash_balance = ?, starting_balance = ? WHERE id = ?",
				new BigDecimal(cash), new BigDecimal(cash), portfolioId);
		return new Investor(token, userId, portfolioId);
	}

	// Başlangıç bakiyesi 50.000 olan lig, sahibi OWNER üye olarak.
	protected Long addLeague(Investor owner, LocalDateTime startAt, LocalDateTime endAt) {
		Long leagueId = jdbcTemplate.queryForObject("""
				INSERT INTO leagues (name, owner_id, starting_balance, start_at, end_at, invite_code)
				VALUES ('Deneme Ligi', ?, 50000, ?, ?, ?) RETURNING id""", Long.class, owner.userId(), startAt, endAt,
				newCode());
		addMember(leagueId, owner, LeagueMemberRole.OWNER);
		return leagueId;
	}

	// Üyeliği ve lig portföyünü açar, portföyün id'sini döner.
	protected Long joinLeague(Long leagueId, Investor investor) {
		addMember(leagueId, investor, LeagueMemberRole.MEMBER);
		return addLeaguePortfolio(leagueId, investor);
	}

	protected Long addLeaguePortfolio(Long leagueId, Investor investor) {
		return jdbcTemplate.queryForObject("""
				INSERT INTO portfolios (user_id, league_id, cash_balance, starting_balance)
				VALUES (?, ?, 50000, 50000) RETURNING id""", Long.class, investor.userId(), leagueId);
	}

	private void addMember(Long leagueId, Investor investor, LeagueMemberRole role) {
		jdbcTemplate.update("INSERT INTO league_members (league_id, user_id, role, joined_at) VALUES (?, ?, ?, ?)",
				leagueId, investor.userId(), role.name(), LOGIN);
	}
}
