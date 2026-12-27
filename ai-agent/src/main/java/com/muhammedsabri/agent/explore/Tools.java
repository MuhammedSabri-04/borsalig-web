// P-13.5 – LLM'in kullanabildiği 12 araç
package com.muhammedsabri.agent.explore;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.StringJoiner;
import java.util.function.Function;
import java.util.regex.Pattern;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.muhammedsabri.agent.api.BorsaligClient;
import com.muhammedsabri.agent.api.Json;
import com.muhammedsabri.agent.api.Request;
import com.muhammedsabri.agent.api.Step;
import com.muhammedsabri.agent.api.World;
import com.muhammedsabri.agent.api.World.Investor;
import com.muhammedsabri.agent.referee.Finding;

import dev.langchain4j.agent.tool.ToolExecutionRequest;
import dev.langchain4j.agent.tool.ToolSpecification;
import dev.langchain4j.model.chat.request.json.JsonArraySchema;
import dev.langchain4j.model.chat.request.json.JsonObjectSchema;

// LLM sadece ne yapılacağını seçer, isteği Java atar. Yanlış ya da yasak bir çağrı ajanı durdurmaz: nedeni LLM'e döner,
// o da başka bir şey dener. Her hedef için yeni bir Tools kurulur.
class Tools {

	private static final int ANSWER_LIMIT = 1_500;
	private static final int MAX_TOGETHER = 5;
	private static final List<String> SIDES = List.of("BUY", "SELL");
	private static final List<String> METHODS = List.of("GET", "POST", "PUT", "DELETE");
	private static final List<String> READY_USERS = List.of(World.ADMIN, World.MANAGER, World.VIEWER);
	private static final DateTimeFormatter TIME = DateTimeFormatter.ISO_LOCAL_DATE_TIME;

	// Adres "/api/v1/" altında kalmalı. Yolda % ve .. kabul edilmez: "/api/v1/../test/clock" yasağı aşardı.
	private static final Pattern PATH = Pattern.compile("/api/v1/[A-Za-z0-9/_-]+(\\?.*)?");

	private static final List<String> ORDER_FIELDS = List.of("id", "status", "symbol", "side", "quantity", "price",
			"commission", "reservedAmount", "reservedQuantity", "rejectReason");

	// LLM'e geri dönecek hata.
	private static class ToolError extends RuntimeException {

		ToolError(String message) {
			super(message);
		}
	}

	private record Tool(ToolSpecification specification, Function<JsonNode, String> action) {
	}

	private final World world;
	private final BorsaligClient client;
	private final Requirements requirements;
	private final List<Finding> suspicions;
	private final Map<String, Tool> tools = new LinkedHashMap<>();
	private LocalDateTime clock = World.START;

	// suspicions: bildirilen şüphelerin ekleneceği liste.
	Tools(World world, Requirements requirements, List<Finding> suspicions) {
		this.world = world;
		this.client = world.client();
		this.requirements = requirements;
		this.suspicions = suspicions;

		add("place_order", "Bir yatırımcı adına piyasa emri verir", order(), this::placeOrder);
		add("place_orders_together", "2-5 emri tam aynı anda gönderir, eşzamanlılık hatası aramak için",
				object().addProperty("orders", JsonArraySchema.builder().items(order().build()).build()).required("orders"),
				this::placeTogether);
		add("cancel_order", "Bekleyen emri iptal eder", object().addEnumProperty("user", investorNames())
				.addIntegerProperty("orderId").required("user", "orderId"), this::cancelOrder);
		add("set_price", "Varlığın güncel fiyatını belirler", object().addStringProperty("symbol")
				.addNumberProperty("price", "0'dan büyük, en fazla 4 ondalık").required("symbol", "price"), this::setPrice);
		add("set_clock", "Uygulamanın saatini ileri alır, piyasaların açık olup olmadığını söyler",
				object().addStringProperty("time", "2026-12-21T19:00:00 biçiminde").required("time"), this::setClock);
		add("process_pending_orders", "Bekleyen emirleri işletir, uygulama bunu kendiliğinden yapmaz", object(),
				arguments -> answer(client.send(World.VIEWER, "POST", "/api/test/orders/process-pending", null)));
		add("finish_league", "Süren ligi hemen bitirir", object().addIntegerProperty("leagueId").required("leagueId"),
				arguments -> answer(client.send(World.VIEWER, "POST",
						"/api/test/leagues/" + wholeNumber(arguments, "leagueId") + "/finish", null)));
		add("get_portfolio", "Portföyün nakdini, bloke tutarını, pozisyonlarını ve bekleyen emirlerini okur",
				object().addEnumProperty("user", investorNames())
						.addIntegerProperty("portfolioId", "Verilmezse kullanıcının kişisel portföyü").required("user"),
				this::readPortfolio);
		add("get_ranking", "Ligin sıralamasını okur", object().addIntegerProperty("leagueId").required("leagueId"),
				arguments -> answer(client.send(world.investors().getFirst().name(), "GET",
						"/api/v1/leagues/" + wholeNumber(arguments, "leagueId") + "/ranking", null)));
		add("get_requirement", "Bir gereksinimin tam metnini okur",
				object().addStringProperty("requirement", "FR-TRD-01 gibi").required("requirement"),
				arguments -> describe(requirement(arguments)));
		add("http_request", "/api/v1 altındaki herhangi bir adrese istek atar. " + String.join(", ", READY_USERS)
				+ " sadece GET atabilir",
				object().addEnumProperty("user", everyone()).addEnumProperty("method", METHODS)
						.addStringProperty("path", "/api/v1/leagues gibi, sorgu parametresi eklenebilir")
						.addStringProperty("body", "JSON metni, gövde yoksa verilmez").required("user", "method", "path"),
				this::httpRequest);
		add("report_suspicion", "Uygulamanın yazılı kurala aykırı davrandığını bildirir",
				object().addStringProperty("requirement", "Aykırı davranılan kuralın numarası")
						.addStringProperty("expected", "Kurala göre ne olmalıydı").addStringProperty("actual", "Ne oldu")
						.required("requirement", "expected", "actual"),
				this::reportSuspicion);
	}

	List<ToolSpecification> specifications() {
		return tools.values().stream().map(Tool::specification).toList();
	}

	String run(ToolExecutionRequest request) {
		Tool tool = tools.get(request.name());
		if (tool == null) {
			return "HATA: " + request.name() + " adında araç yok. Araçlar: " + String.join(", ", tools.keySet());
		}
		try {
			String answer = tool.action().apply(Json.parse(request.arguments()));
			return answer.length() <= ANSWER_LIMIT ? answer : answer.substring(0, ANSWER_LIMIT) + "… (kısaltıldı)";
		} catch (ToolError | IllegalArgumentException e) {
			// IllegalArgumentException: adres geçersiz karakter içeriyor.
			return "HATA: " + e.getMessage();
		}
	}

	// Emir araçları

	private String placeOrder(JsonNode arguments) {
		return orderAnswer(client.send(orderRequest(arguments)));
	}

	private String placeTogether(JsonNode arguments) {
		List<Request> requests = new ArrayList<>();
		arguments.path("orders").forEach(order -> requests.add(orderRequest(order)));
		if (requests.size() < 2 || requests.size() > MAX_TOGETHER) {
			throw new ToolError("orders listesinde 2-" + MAX_TOGETHER + " emir olmalı");
		}
		StringJoiner answers = new StringJoiner("\n");
		client.sendTogether(requests).forEach(step -> answers.add(orderAnswer(step)));
		return answers.toString();
	}

	private Request orderRequest(JsonNode order) {
		Investor investor = investor(order);
		String symbol = text(order, "symbol");
		if (!world.instrumentIds().containsKey(symbol)) {
			throw new ToolError(symbol + " diye bir varlık yok. Varlıklar: " + world.instrumentIds().keySet());
		}
		long quantity = wholeNumber(order, "quantity");
		if (quantity != (int) quantity) {
			throw new ToolError("Bu kadar büyük adedi http_request ile dene");
		}
		return world.orderRequest(investor, portfolioId(order, investor), choice(order, "side", SIDES), symbol,
				(int) quantity);
	}

	private String cancelOrder(JsonNode arguments) {
		return orderAnswer(client.send(investor(arguments).name(), "POST",
				"/api/v1/orders/" + wholeNumber(arguments, "orderId") + "/cancel", null));
	}

	// Ortam araçları

	private String setPrice(JsonNode arguments) {
		String symbol = text(arguments, "symbol");
		if (!world.instrumentIds().containsKey(symbol)) {
			throw new ToolError(symbol + " diye bir varlık yok. Varlıklar: " + world.instrumentIds().keySet());
		}
		String price = text(arguments, "price");
		if (!price.matches("-?\\d{1,20}(\\.\\d{1,20})?")) {
			throw new ToolError("price bir sayı olmalı: " + price);
		}
		Step step = client.send(World.VIEWER, "POST", "/api/test/prices/" + symbol + "?price=" + price, null);
		return step.status() == 200 ? "200 " + symbol + " = " + price : answer(step);
	}

	private String setClock(JsonNode arguments) {
		String text = text(arguments, "time");
		LocalDateTime time;
		try {
			time = LocalDateTime.parse(text);
		} catch (DateTimeParseException e) {
			throw new ToolError("time 2026-12-21T19:00:00 biçiminde olmalı: " + text);
		}
		// Geri alınan saat gerçekte olmayan durumlar üretir: bitmiş lig yeniden sürer, işlem gelecekte yapılmış görünür.
		if (time.isBefore(clock)) {
			throw new ToolError("Saat geri alınamaz, şu an " + clock.format(TIME));
		}
		if (time.isAfter(World.START.plusYears(1))) {
			throw new ToolError("Saat en fazla " + World.START.plusYears(1).format(TIME) + " olabilir");
		}
		Step step = client.send(World.VIEWER, "POST", "/api/test/clock?now=" + time.format(TIME), null);
		if (step.status() != 200) {
			return answer(step);
		}
		clock = time;
		return "200 saat " + clock.format(TIME) + ", " + markets();
	}

	private String markets() {
		StringJoiner markets = new StringJoiner(", ");
		// Bilgi okumasıdır, denemenin adımlarına yazılmaz.
		client.observer().send(World.VIEWER, "GET", "/api/v1/markets", null).data().forEach(market -> markets
				.add(market.path("code").asText() + (market.path("open").asBoolean() ? " açık" : " kapalı") + " ("
						+ market.path("openTime").asText() + "-" + market.path("closeTime").asText()
						+ (market.path("weekendOpen").asBoolean() ? ", hafta sonu da açık" : "") + ", komisyon "
						+ market.path("commissionRate").asText() + ")"));
		return "piyasalar: " + markets;
	}

	// Okuma araçları

	private String readPortfolio(JsonNode arguments) {
		Investor investor = investor(arguments);
		long id = portfolioId(arguments, investor);
		Step portfolio = client.send(investor.name(), "GET", "/api/v1/portfolios/" + id, null);
		if (portfolio.status() != 200) {
			return answer(portfolio);
		}
		Step pending = client.send(investor.name(), "GET", "/api/v1/orders?status=PENDING&portfolioId=" + id, null);
		StringJoiner orders = new StringJoiner(", ", "[", "]");
		pending.data().path("content").forEach(order -> orders.add(Json.write(only(order, ORDER_FIELDS))));
		return answer(portfolio) + "\nbekleyen emirler: " + orders;
	}

	private static String describe(Requirement requirement) {
		return requirement + "\nYetki: " + requirement.access() + "\nKabul kriteri: " + requirement.criterion();
	}

	// Genel istek

	private String httpRequest(JsonNode arguments) {
		String user = choice(arguments, "user", everyone());
		String method = choice(arguments, "method", METHODS);
		String path = text(arguments, "path");
		if (!PATH.matcher(path).matches()) {
			throw new ToolError("Adres /api/v1/ ile başlamalı ve yolunda sadece harf, rakam, / _ - olmalı. "
					+ "Fiyat, saat, bekleyen emir ve lig bitirme için ayrı araçlar var");
		}
		if (READY_USERS.contains(user) && !method.equals("GET")) {
			throw new ToolError(user + " sadece GET atabilir: yönetim kayıtları bütün denemelerin ortak kaydıdır");
		}
		JsonNode body = arguments.path("body");
		boolean empty = body.isMissingNode() || body.isNull() || body.isTextual() && body.asText().isBlank();
		return answer(client.send(user, method, path,
				empty || method.equals("GET") ? null : body.isTextual() ? body.asText() : Json.write(body)));
	}

	// Şüphe

	private String reportSuspicion(JsonNode arguments) {
		Requirement requirement = requirement(arguments);
		List<Step> steps = world.steps();
		if (steps.isEmpty()) {
			throw new ToolError("Önce dene: henüz hiçbir istek atılmadı");
		}
		Finding suspicion = Finding.yellow(requirement.no(), text(arguments, "expected"), text(arguments, "actual"),
				steps.getLast().toString());
		// Aynı kural için ikinci bildirim yeni bilgi vermez.
		if (suspicions.stream().noneMatch(each -> each.rule().equals(suspicion.rule()))) {
			suspicions.add(suspicion);
		}
		return "Kaydedildi";
	}

	// LLM'e konuşmanın başında verilen bilgi.
	String describeWorld() {
		StringJoiner text = new StringJoiner("\n");
		text.add("Saat " + clock.format(TIME) + " (Pazartesi), " + markets());
		for (Investor investor : world.investors()) {
			text.add(investor.name() + ": kullanıcı id " + investor.userId() + ", kişisel portföy id "
					+ investor.portfolioId() + ", nakit 100000.00, pozisyon yok");
		}
		StringJoiner instruments = new StringJoiner(", ");
		world.instrumentIds().forEach((symbol, id) -> instruments
				.add(symbol + " (id " + id + ") " + World.startPrice(symbol).toPlainString()));
		text.add("Varlıklar ve fiyatları: " + instruments);
		// Bozuk istek senaryosu "-1" adlı sektör gibi kayıtlar bırakır, model bunları hata sanmıştı.
		return text.add("Listelerde önceki denemelerden kalan garip adlı sektör, lig ve varlıklar olabilir, hata değildir")
				.toString();
	}

	// Cevabın kısa hâli

	private static String orderAnswer(Step step) {
		return step.status() == 200 ? "200 " + Json.write(only(step.data(), ORDER_FIELDS)) : answer(step);
	}

	private static String answer(Step step) {
		if (step.status() == 200) {
			return "200 " + (step.data().isMissingNode() || step.data().isNull() ? "" : Json.write(step.data()));
		}
		JsonNode error = step.json().path("exception");
		JsonNode message = error.path("message");
		return error.isMissingNode() ? step.status() + " " + step.response()
				: step.status() + " kod " + step.errorCode() + ": "
						+ (message.isTextual() ? message.asText() : message.toString());
	}

	// Dolu alanlardan sadece istenenler.
	private static ObjectNode only(JsonNode node, List<String> fields) {
		ObjectNode result = Json.MAPPER.createObjectNode();
		fields.stream().filter(node::hasNonNull).forEach(field -> result.set(field, node.get(field)));
		return result;
	}

	// Parametreler

	private Investor investor(JsonNode arguments) {
		String name = choice(arguments, "user", investorNames());
		return world.investors().stream().filter(each -> each.name().equals(name)).findFirst().orElseThrow();
	}

	private static long portfolioId(JsonNode arguments, Investor investor) {
		return arguments.hasNonNull("portfolioId") ? wholeNumber(arguments, "portfolioId") : investor.portfolioId();
	}

	private Requirement requirement(JsonNode arguments) {
		String no = text(arguments, "requirement");
		Requirement requirement = requirements.find(no);
		if (requirement == null) {
			throw new ToolError(no + " numaralı gereksinim yok");
		}
		return requirement;
	}

	private static String text(JsonNode arguments, String name) {
		String value = arguments.path(name).asText("").strip();
		if (value.isEmpty()) {
			throw new ToolError(name + " parametresi eksik");
		}
		return value;
	}

	private static String choice(JsonNode arguments, String name, List<String> allowed) {
		String value = text(arguments, name);
		if (!allowed.contains(value)) {
			throw new ToolError(name + " şunlardan biri olmalı: " + allowed);
		}
		return value;
	}

	// Modeller tam sayıyı bazen "5" ya da 5.0 diye yazar.
	private static long wholeNumber(JsonNode arguments, String name) {
		String value = text(arguments, name);
		if (!value.matches("-?\\d{1,18}(\\.0+)?")) {
			throw new ToolError(name + " tam sayı olmalı: " + value);
		}
		return Long.parseLong(value.replaceFirst("\\..*", ""));
	}

	private List<String> investorNames() {
		return world.investors().stream().map(Investor::name).toList();
	}

	private List<String> everyone() {
		List<String> names = new ArrayList<>(investorNames());
		names.addAll(READY_USERS);
		names.add(BorsaligClient.ANONYMOUS);
		return names;
	}

	// Araç tanımları

	private JsonObjectSchema.Builder order() {
		return object().addEnumProperty("user", investorNames()).addStringProperty("symbol", "THYAO gibi")
				.addEnumProperty("side", SIDES).addIntegerProperty("quantity")
				.addIntegerProperty("portfolioId", "Verilmezse kullanıcının kişisel portföyü")
				.required("user", "symbol", "side", "quantity");
	}

	private static JsonObjectSchema.Builder object() {
		return JsonObjectSchema.builder();
	}

	private void add(String name, String description, JsonObjectSchema.Builder parameters,
			Function<JsonNode, String> action) {
		tools.put(name, new Tool(ToolSpecification.builder().name(name).description(description)
				.parameters(parameters.build()).build(), action));
	}
}
