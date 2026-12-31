// P-13.3 – Endpoint'lerin yetki tablosu (INV-08), P-13.5 – LLM'e verilen adres listesi, P-9.7 – bildirim silme
package com.muhammedsabri.agent.scenario;

import static com.muhammedsabri.agent.scenario.Endpoint.MISSING_ID;
import static com.muhammedsabri.agent.scenario.Endpoint.OPEN;
import static com.muhammedsabri.agent.scenario.Endpoint.SIGNED_IN;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import com.muhammedsabri.agent.api.World;

// requirements.md'den elle yazıldı: "Yetki" sütunu ve "Roller ve varsayılan yetkiler" tablosu. Uygulamadan okunsaydı
// yanlış verilmiş bir yetki burada da yanlış olur, hata görünmezdi. Yeni endpoint gelince buraya satır eklenir.
public final class EndpointTable {

	// World'deki yatırımcıların hepsi aynı roldedir.
	static final String INVESTOR = "yatirimci1";

	static final Map<String, Set<String>> CODES_BY_USER = Map.of(
			World.ADMIN, Set.of("USER_READ", "USER_CREATE", "USER_UPDATE", "USER_DELETE", "ROLE_MANAGE", "MARKET_MANAGE",
					"INSTRUMENT_CREATE", "INSTRUMENT_UPDATE", "INSTRUMENT_DELETE", "MARKET_EVENT_TRIGGER",
					"ANNOUNCEMENT_CREATE", "ANNOUNCEMENT_UPDATE", "ANNOUNCEMENT_DELETE", "REPORT_READ", "LEAGUE_READ"),
			World.MANAGER, Set.of("MARKET_MANAGE", "INSTRUMENT_CREATE", "INSTRUMENT_UPDATE", "INSTRUMENT_DELETE",
					"MARKET_EVENT_TRIGGER", "ANNOUNCEMENT_CREATE", "ANNOUNCEMENT_UPDATE", "ANNOUNCEMENT_DELETE",
					"REPORT_READ", "LEAGUE_READ"),
			INVESTOR, Set.of("ORDER_CREATE", "ORDER_CANCEL", "PORTFOLIO_READ", "LEAGUE_CREATE", "LEAGUE_JOIN",
					"LEAGUE_READ", "WATCHLIST_MANAGE", "ALERT_MANAGE"),
			World.VIEWER, Set.of("LEAGUE_READ"));

	private static final String PASSWORD = UUID.randomUUID().toString();

	private static final String LEAGUE = "{'name':'Örnek lig','startingBalance':50000,'startAt':'2026-12-22T11:00:00',"
			+ "'endAt':'2026-12-24T11:00:00','marketCodes':['BIST']}";
	private static final String MARKET = "{'code':'AJAN','name':'Örnek piyasa','currency':'TRY','openTime':'10:00:00',"
			+ "'closeTime':'18:00:00','commissionRate':0.002,'weekendOpen':false,'active':true}";
	private static final String ANNOUNCEMENT = "{'title':'Örnek duyuru','body':'Örnek metin'}";
	private static final String SECTOR = "{'name':'Örnek sektör'}";
	private static final String WATCHLIST = "{'name':'Örnek liste'}";

	static final List<Endpoint> ALL = List.of(
			// Kimlik ve profil (AUTH)
			row("POST", "/api/v1/auth/register", OPEN,
					"{'email':'ornek-kayit@ajan.test','password':'" + PASSWORD + "','displayName':'Örnek'}"),
			row("POST", "/api/v1/auth/login", OPEN, "{'email':'olmayan@ajan.test','password':'" + PASSWORD + "'}"),
			row("POST", "/api/v1/auth/logout", SIGNED_IN),
			row("GET", "/api/v1/users/me", SIGNED_IN),
			row("PUT", "/api/v1/users/me", SIGNED_IN, "{'displayName':'Örnek'}"),
			// Eski şifre yanlıştır: istek hiçbir hesabın şifresini değiştirmez.
			row("PUT", "/api/v1/users/me/password", SIGNED_IN,
					"{'oldPassword':'" + PASSWORD + "','newPassword':'" + PASSWORD + "'}"),
			// Kullanıcı ve rol yönetimi (USR, ROLE)
			row("GET", "/api/v1/admin/users", "USER_READ"),
			row("GET", "/api/v1/admin/users/{id}", "USER_READ"),
			row("POST", "/api/v1/admin/users", "USER_CREATE", "{'email':'ornek-yonetim@ajan.test','password':'" + PASSWORD
					+ "','displayName':'Örnek','role':'VIEWER'}"),
			row("PUT", "/api/v1/admin/users/{id}/role", "USER_UPDATE", "{'role':'VIEWER'}"),
			row("PUT", "/api/v1/admin/users/{id}/active", "USER_UPDATE", "{'active':true}"),
			row("DELETE", "/api/v1/admin/users/{id}", "USER_DELETE"),
			row("GET", "/api/v1/admin/roles", "ROLE_MANAGE"),
			row("GET", "/api/v1/admin/permissions", "ROLE_MANAGE"),
			row("PUT", "/api/v1/admin/roles/{id}/permissions", "ROLE_MANAGE", "{'permissions':['LEAGUE_READ']}"),
			// Piyasa, sektör ve varlık (MKT)
			row("GET", "/api/v1/markets", SIGNED_IN),
			row("POST", "/api/v1/admin/markets", "MARKET_MANAGE", MARKET),
			row("PUT", "/api/v1/admin/markets/{id}", "MARKET_MANAGE", MARKET),
			row("DELETE", "/api/v1/admin/markets/{id}", "MARKET_MANAGE"),
			row("GET", "/api/v1/sectors", SIGNED_IN),
			row("POST", "/api/v1/admin/sectors", "MARKET_MANAGE", SECTOR),
			row("PUT", "/api/v1/admin/sectors/{id}", "MARKET_MANAGE", SECTOR),
			row("DELETE", "/api/v1/admin/sectors/{id}", "MARKET_MANAGE"),
			row("GET", "/api/v1/instruments", SIGNED_IN),
			row("GET", "/api/v1/instruments/{id}", SIGNED_IN),
			row("GET", "/api/v1/instruments/{id}/prices", SIGNED_IN),
			row("POST", "/api/v1/admin/instruments", "INSTRUMENT_CREATE", "{'marketId':" + MISSING_ID + ",'sectorId':"
					+ MISSING_ID + ",'symbol':'AJAN','name':'Örnek varlık','initialPrice':10}"),
			row("PUT", "/api/v1/admin/instruments/{id}", "INSTRUMENT_UPDATE",
					"{'name':'Örnek varlık','sectorId':" + MISSING_ID + ",'active':true}"),
			row("DELETE", "/api/v1/admin/instruments/{id}", "INSTRUMENT_DELETE"),
			// Simülatör ve piyasa olayı (SIM)
			row("GET", "/api/v1/admin/simulator", "MARKET_EVENT_TRIGGER"),
			row("POST", "/api/v1/admin/simulator/pause", "MARKET_EVENT_TRIGGER"),
			row("POST", "/api/v1/admin/simulator/resume", "MARKET_EVENT_TRIGGER"),
			row("POST", "/api/v1/admin/market-events", "MARKET_EVENT_TRIGGER",
					"{'targetType':'MARKET','targetId':" + MISSING_ID + ",'percent':5}"),
			// Emir ve portföy (TRD, PRT)
			row("POST", "/api/v1/orders", "ORDER_CREATE", "{'portfolioId':" + MISSING_ID + ",'instrumentId':" + MISSING_ID
					+ ",'side':'BUY','type':'MARKET','quantity':1}"),
			new Endpoint("GET", "/api/v1/orders", "portfolioId=" + MISSING_ID, "PORTFOLIO_READ", null),
			row("POST", "/api/v1/orders/{id}/cancel", "ORDER_CANCEL"),
			row("GET", "/api/v1/portfolios", "PORTFOLIO_READ"),
			row("GET", "/api/v1/portfolios/{id}", "PORTFOLIO_READ"),
			row("GET", "/api/v1/portfolios/{id}/trades", "PORTFOLIO_READ"),
			// Lig (LGE)
			row("GET", "/api/v1/leagues", "LEAGUE_READ"),
			row("GET", "/api/v1/leagues/{id}", "LEAGUE_READ"),
			row("GET", "/api/v1/leagues/{id}/ranking", "LEAGUE_READ"),
			row("POST", "/api/v1/leagues", "LEAGUE_CREATE", LEAGUE),
			row("PUT", "/api/v1/leagues/{id}", "LEAGUE_CREATE", LEAGUE),
			row("DELETE", "/api/v1/leagues/{id}", "LEAGUE_CREATE"),
			row("DELETE", "/api/v1/leagues/{id}/members/{userId}", "LEAGUE_CREATE"),
			row("POST", "/api/v1/leagues/join", "LEAGUE_JOIN", "{'inviteCode':'AAAAAAAA'}"),
			row("POST", "/api/v1/leagues/{id}/leave", "LEAGUE_JOIN"),
			// İzleme listesi ve alarm (WCH, ALR)
			row("GET", "/api/v1/watchlists", "WATCHLIST_MANAGE"),
			row("POST", "/api/v1/watchlists", "WATCHLIST_MANAGE", WATCHLIST),
			row("PUT", "/api/v1/watchlists/{id}", "WATCHLIST_MANAGE", WATCHLIST),
			row("DELETE", "/api/v1/watchlists/{id}", "WATCHLIST_MANAGE"),
			row("POST", "/api/v1/watchlists/{id}/items", "WATCHLIST_MANAGE", "{'instrumentId':" + MISSING_ID + "}"),
			row("DELETE", "/api/v1/watchlists/{id}/items/{instrumentId}", "WATCHLIST_MANAGE"),
			row("GET", "/api/v1/alerts", "ALERT_MANAGE"),
			row("POST", "/api/v1/alerts", "ALERT_MANAGE",
					"{'instrumentId':" + MISSING_ID + ",'condition':'ABOVE','targetPrice':1000}"),
			row("DELETE", "/api/v1/alerts/{id}", "ALERT_MANAGE"),
			// Bildirim, duyuru, rapor (NTF, ANN, RPT)
			row("GET", "/api/v1/notifications", SIGNED_IN),
			row("GET", "/api/v1/notifications/unread-count", SIGNED_IN),
			row("PUT", "/api/v1/notifications/{id}/read", SIGNED_IN),
			row("PUT", "/api/v1/notifications/read-all", SIGNED_IN),
			row("DELETE", "/api/v1/notifications/{id}", SIGNED_IN),
			row("DELETE", "/api/v1/notifications/read", SIGNED_IN),
			row("GET", "/api/v1/announcements", SIGNED_IN),
			row("POST", "/api/v1/announcements", "ANNOUNCEMENT_CREATE", ANNOUNCEMENT),
			row("PUT", "/api/v1/announcements/{id}", "ANNOUNCEMENT_UPDATE", ANNOUNCEMENT),
			row("DELETE", "/api/v1/announcements/{id}", "ANNOUNCEMENT_DELETE"),
			row("GET", "/api/v1/admin/reports", "REPORT_READ"));

	private EndpointTable() {
	}

	// Yatırımcının çağırabildiği adresler, gövdeleriyle. prefixes: "/api/v1/leagues" gibi, sadece ilgili alan verilir.
	public static String forInvestor(List<String> prefixes) {
		StringBuilder text = new StringBuilder();
		for (Endpoint endpoint : ALL) {
			if (prefixes.stream().anyMatch(endpoint.path()::startsWith)
					&& (!endpoint.needsCode() || CODES_BY_USER.get(INVESTOR).contains(endpoint.access()))) {
				text.append(endpoint).append(endpoint.query() == null ? "" : "?" + endpoint.query())
						.append(endpoint.body() == null ? "" : " " + endpoint.body()).append('\n');
			}
		}
		return text.toString().replace(String.valueOf(MISSING_ID), "<id>").replace(PASSWORD, "<sifre>");
	}

	static Optional<Endpoint> find(String method, String path) {
		return ALL.stream().filter(each -> each.method().equals(method) && each.path().equals(path)).findFirst();
	}

	private static Endpoint row(String method, String path, String access) {
		return new Endpoint(method, path, null, access, null);
	}

	// Gövde okunaklı olsun diye tek tırnakla yazılır.
	private static Endpoint row(String method, String path, String access, String body) {
		return new Endpoint(method, path, null, access, body.replace('\'', '"'));
	}
}
