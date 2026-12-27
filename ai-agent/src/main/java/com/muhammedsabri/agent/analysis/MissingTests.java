// P-13.6 – Eksik test analizi (NFR-TST-07)
package com.muhammedsabri.agent.analysis;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

import com.fasterxml.jackson.databind.JsonNode;
import com.muhammedsabri.agent.api.Json;
import com.muhammedsabri.agent.explore.ChangedCode;
import com.muhammedsabri.agent.explore.Requirement;
import com.muhammedsabri.agent.explore.Requirements;
import com.muhammedsabri.agent.llm.LlmGateway;
import com.muhammedsabri.agent.llm.LlmLimitReached;
import com.muhammedsabri.agent.llm.LlmUnavailable;
import com.muhammedsabri.agent.llm.Prompts;
import com.muhammedsabri.agent.llm.RequestFailed;

import dev.langchain4j.agent.tool.ToolExecutionRequest;
import dev.langchain4j.agent.tool.ToolSpecification;
import dev.langchain4j.model.chat.request.json.JsonArraySchema;
import dev.langchain4j.model.chat.request.json.JsonObjectSchema;

// untested: numarası hiçbir testte geçmeyen gereksinimler. unnumbered: adında numara olmayan testler. İkisini Java sayar.
// gaps: LLM'in testleri okuyup bulduğu denenmeyen durumlar, öneridir. note: LLM'e neden sorulamadığı, sorulduysa null.
public record MissingTests(List<String> untested, List<String> unnumbered, List<Gap> gaps, String note) {

	// quote: kabul kriterinin denenmeyen parçası, birebir alıntı. missing: LLM'in açıklaması, yazmadıysa boş.
	public record Gap(String requirement, String quote, String missing) {
	}

	private static final int ASKED = 8;
	private static final int CODE_LIMIT = 2_000;
	private static final int TEXT_LIMIT = 300;
	private static final int SHORTEST_QUOTE = 8;
	private static final String UNTESTED = "yok";

	private static final ToolSpecification REPORT = ToolSpecification.builder().name("report_review")
			.description("Kabul kriterlerinin her parçasını hangi testin denediğini bildirir")
			.parameters(JsonObjectSchema.builder().addProperty("parts", JsonArraySchema.builder()
					.items(JsonObjectSchema.builder()
							.addStringProperty("requirement", "Gereksinim numarası, ör. FR-TRD-01")
							.addStringProperty("quote", "Kabul kriterinin bir parçası, birebir kopya")
							.addStringProperty("tested_by", "Bu parçayı deneyen testin adı, hiçbir test denemiyorsa: yok")
							.addStringProperty("missing_case", "tested_by yok ise hangi durum denenmiyor, tek kısa Türkçe cümle. "
									+ "Değilse boş")
							.required("requirement", "quote", "tested_by", "missing_case").build())
					.build()).required("parts").build())
			.build();

	// attempts: LLM cevap vermezse en fazla kaç kez sorulacağı. Pipeline beklemesin diye orada 1'dir.
	public static MissingTests find(Requirements requirements, TestCatalog tests, ChangedCode changes, LlmGateway llm,
			int attempts) {
		List<String> untested = requirements.all().stream()
				.filter(each -> isExpectedInTests(each) && tests.count(each.no()) == 0).map(Requirement::toString).toList();
		List<String> unnumbered = tests.tests().stream().filter(test -> test.rules().isEmpty())
				.map(test -> test.className() + "#" + test.method()).toList();
		List<Requirement> asked = requirements.all().stream()
				.filter(each -> isExpectedInTests(each) && tests.count(each.no()) > 0)
				.sorted(Comparator.comparing((Requirement each) -> !changes.areas().contains(each.area()))
						.thenComparing(each -> tests.count(each.no())))
				.limit(ASKED).toList();
		try {
			List<ToolExecutionRequest> calls = llm.askCarefully(attempts, Prompts.MISSING_TESTS, question(asked, tests), REPORT)
					.toolExecutionRequests();
			return new MissingTests(untested, unnumbered, read(calls, asked), null);
		} catch (LlmLimitReached | LlmUnavailable | RequestFailed e) {
			return new MissingTests(untested, unnumbered, List.of(), e.getMessage());
		}
	}

	// NFR'lerde bu hücre "Doğrulama"dır. Pipeline veya kod incelemesiyle doğrulanan bir kuralın testi olmaz.
	private static boolean isExpectedInTests(Requirement requirement) {
		String verification = requirement.access().toLowerCase(Locale.ROOT);
		return !requirement.no().startsWith("NFR-") || verification.contains("unit") || verification.contains("integration")
				|| verification.contains("e2e");
	}

	private static String question(List<Requirement> asked, TestCatalog tests) {
		StringBuilder question = new StringBuilder();
		for (Requirement requirement : asked) {
			// Kod sığmazsa bile bütün test adları görünür, yoksa denenen durum "eksik" sanılırdı.
			StringBuilder names = new StringBuilder();
			StringBuilder code = new StringBuilder();
			tests.of(requirement.no()).forEach(test -> {
				names.append("- ").append(test.displayName()).append('\n');
				code.append(test.code()).append("\n\n");
			});
			question.append(Prompts.testsOf(requirement + "\nKabul kriteri: " + requirement.criterion(), names.toString(),
					Prompts.shorten(code.toString(), CODE_LIMIT)));
		}
		return question.toString();
	}

	// Uydurma beklenti elenir: durum, sorulan bir gereksinimin kriterinde gerçekten yazan bir cümleye dayanmalıdır.
	private static List<Gap> read(List<ToolExecutionRequest> calls, List<Requirement> asked) {
		List<Gap> gaps = new ArrayList<>();
		for (ToolExecutionRequest call : calls) {
			for (JsonNode node : Json.parse(call.arguments()).path("parts")) {
				String no = node.path("requirement").asText().strip();
				String quote = node.path("quote").asText().strip();
				String missing = node.path("missing_case").asText().strip();
				boolean isWritten = plain(quote).length() >= SHORTEST_QUOTE && asked.stream()
						.anyMatch(each -> each.no().equals(no) && plain(each.title() + " " + each.criterion()).contains(plain(quote)));
				if (isWritten && plain(node.path("tested_by").asText()).equals(UNTESTED)) {
					gaps.add(new Gap(no, Prompts.shorten(quote, TEXT_LIMIT), Prompts.shorten(missing, TEXT_LIMIT)));
				}
			}
		}
		return List.copyOf(gaps);
	}

	// Model kopyalarken ` ve * işaretlerini, boşlukları ve sondaki noktayı değiştirebiliyor.
	private static String plain(String text) {
		return text.replaceAll("[`*\"“”]", "").replaceAll("\\s+", " ").replaceAll("[.…]+$", "").strip()
				.toLowerCase(Locale.of("tr"));
	}
}
