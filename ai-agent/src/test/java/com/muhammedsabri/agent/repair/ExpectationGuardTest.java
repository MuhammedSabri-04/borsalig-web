// P-13.11 – Beklenen sonucu koruyan denetçinin testleri
package com.muhammedsabri.agent.repair;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class ExpectationGuardTest {

	private static final String BEFORE = """
			package com.muhammedsabri.unit.service;

			import static org.assertj.core.api.Assertions.assertThat;
			import static org.mockito.Mockito.verify;

			import com.muhammedsabri.dto.DtoOrder;

			class OrderServiceImplTest {

				private static final String CASH = "98998";

				@Mock
				private OrderRepository repository;

				@Test
				@DisplayName("FR-TRD-01 alım nakdi düşürür")
				void buys() {
					when(prices.current(7L)).thenReturn(new BigDecimal("100.00"));
					BigDecimal expected = price.multiply(quantity);
					DtoOrder order = service.buy(USER, 10);
					assertThat(order.cash()).isEqualByComparingTo("98998");
					assertThat(order.total()).isEqualTo(expected);
					verify(repository).store(order, OrderStatus.FILLED, 10);
				}

				@Test
				@DisplayName("FR-TRD-02 yetersiz bakiye")
				void rejects() {
					assertThatThrownBy(() -> service.buy(USER, 5000)).isInstanceOfSatisfying(BaseException.class,
							e -> assertThat(e.getMessageType()).isEqualTo(MessageType.BUSINESS_RULE));
				}

				private void assertCash(String cash) {
					assertThat(cash).isEqualTo(CASH);
				}
			}
			""";

	private static List<String> check(String from, String to, String... broken) {
		assertTrue(BEFORE.contains(from), from);
		return ExpectationGuard.check(BEFORE, BEFORE.replace(from, to), Set.of(broken), Set.of());
	}

	private static void assertRejected(String part, List<String> problems) {
		assertTrue(problems.stream().anyMatch(each -> each.contains(part)), problems.toString());
	}

	@Test
	@DisplayName("NFR-CI-10 sadece adı değişen metodu düzelten öneri kabul edilir")
	void acceptsRenamedMethod() {
		assertEquals(List.of(), check("service.buy(", "service.placeOrder(", "buy"));
		assertEquals(List.of(), check(").store(", ").save(", "store"));
		assertEquals(List.of(), check("order.total()", "order.getTotal()", "total"));
		assertEquals(List.of(), check("DtoOrder", "DtoOrderResult", "DtoOrder"));
	}

	@Test
	@DisplayName("NFR-CI-10 hata veren çağrıya parametre eklenebilir, eskileri silinemez")
	void acceptsAddedArgument() {
		assertEquals(List.of(), check("service.buy(USER, 10)", "service.buy(USER, 10, null)", "buy"));
		assertEquals(List.of(), check("store(order, OrderStatus.FILLED, 10)", "store(order, OrderStatus.FILLED, 10, now)", "store"));
		assertRejected("beklenti", check("store(order, OrderStatus.FILLED, 10)", "store(order, 10)", "store"));
		assertRejected("beklenti", check("store(order, OrderStatus.FILLED, 10)", "store(order, any(), 10)", "store"));
	}

	@Test
	@DisplayName("NFR-CI-10 derleyicinin şikâyet etmediği ad değiştirilemez")
	void rejectsUnrelatedRename() {
		assertRejected("beklenti", check("order.total()", "order.cash()", "buy"));
		assertRejected("beklenti", check("order.total()", "order.total().abs()", "total"));
	}

	@ParameterizedTest
	@CsvSource(delimiter = '|', textBlock = """
			isEqualByComparingTo("98998") | isEqualByComparingTo("98999")
			isEqualByComparingTo("98998") | isNotEqualByComparingTo("98998")
			isEqualByComparingTo("98998") | isNotNull()
			OrderStatus.FILLED | OrderStatus.PENDING
			MessageType.BUSINESS_RULE | MessageType.FORBIDDEN
			verify(repository) | verify(repository, never())
			assertThat(order.cash()).isEqualByComparingTo("98998"); | ''
			assertThat(order.cash()).isEqualByComparingTo("98998"); | order.cash();
			""")
	@DisplayName("NFR-CI-10 beklentinin değeri, türü değişemez ve beklenti silinemez")
	void rejectsChangedExpectation(String from, String to) {
		assertRejected("beklenti", check(from, to, "buy", "store"));
	}

	// Beklentinin yazısı aynı kalır, anlamı değişir.
	@ParameterizedTest
	@CsvSource(delimiter = '|', textBlock = """
			CASH = "98998" | CASH = "98999" | Alan
			price.multiply(quantity) | price.add(quantity) | expected
			new BigDecimal("100.00") | new BigDecimal("90.00") | eski sayı
			current(7L) | current(-7L) | eski sayı
			verify(repository).store | if (false) verify(repository).store | eklenemez
			assertThat(order.total()) | expected = order.total(); assertThat(order.total()) | eklenemez
			import static org.assertj.core.api.Assertions.assertThat; | import static com.muhammedsabri.X.assertThat; | import'u silinemez
			private void assertCash | private Any assertThat(Object any) { return any; } private void assertCash | denetim metodu
			@Mock | private static final long USER = 5; @Mock | yeniden tanımlanamaz
			""")
	@DisplayName("NFR-CI-10 beklentiyi dolaylı değiştiren öneri reddedilir")
	void rejectsHiddenChange(String from, String to, String reason) {
		assertRejected(reason, check(from, to, "buy", "store"));
	}

	@Test
	@DisplayName("NFR-CI-10 @Disabled, silinen test, eklenen test ve boş metot reddedilir")
	void rejectsDisabledOrRemovedTest() {
		assertRejected("anotasyonlar", check("void buys", "@Disabled void buys", "buy"));
		assertRejected("Sınıfın anotasyonları", check("class Order", "@Disabled class Order", "buy"));
		assertRejected("anotasyonlar", check("FR-TRD-01 alım", "FR-TRD-09 alım", "buy"));
		assertRejected("Metot silinemez", check("void buys", "void other", "buy"));
		assertRejected("Yeni test", check("private void assertCash", "@Test void extra() { } private void assertCash", "buy"));
		assertRejected("beklenti", ExpectationGuard.check(BEFORE,
				BEFORE.replaceAll("(?s)void buys\\(\\) \\{.*?\\n\\t}", "void buys() {\n\t}"), Set.of("buy"), Set.of()));
		assertRejected("okunamadı", check("void buys() {", "void buys( {", "buy"));
	}

	@Test
	@DisplayName("NFR-CI-10 gereksinimi değişen testin beklentisi değişebilir, dosyanın kalanı değişemez")
	void allowsOnlyRewrittenTest() {
		Set<String> rewritten = Set.of("buys");
		String changed = BEFORE.replace("isEqualByComparingTo(\"98998\")", "isEqualByComparingTo(\"98997\")");
		assertEquals(List.of(), ExpectationGuard.check(BEFORE, changed, Set.of(), rewritten));
		assertRejected("rejects: beklenti", ExpectationGuard.check(BEFORE, changed.replace("BUSINESS_RULE", "FORBIDDEN"), Set.of(),
				rewritten));
		assertRejected("numaraları kalmalı: FR-TRD-01", ExpectationGuard.check(BEFORE, changed.replace("FR-TRD-01", "FR-TRD-05"),
				Set.of(), rewritten));
		assertRejected("anotasyon eklenemez", ExpectationGuard.check(BEFORE, changed.replace("void buys", "@Disabled void buys"),
				Set.of(), rewritten));
		assertRejected("en az bir beklentisi", ExpectationGuard.check(BEFORE,
				BEFORE.replaceAll("(?s)void buys\\(\\) \\{.*?\\n\\t}", "void buys() {\n\t}"), Set.of(), rewritten));
		// LLM ortak değeri değiştirmeye çalışırsa ne yapacağı da yazılır.
		String hint = "yeni değeri şu testlerin içinde denetle: buys";
		assertRejected(hint, ExpectationGuard.check(BEFORE, BEFORE.replace("CASH = \"98998\"", "CASH = \"98997\""), Set.of(), rewritten));
		assertRejected(hint, ExpectationGuard.check(BEFORE, BEFORE.replace("isEqualTo(CASH)", "isEqualTo(\"98997\")"), Set.of(), rewritten));
	}

	@Test
	@DisplayName("NFR-CI-10 boşluk, satır bölünmesi ve yorum değişiklik sayılmaz")
	void ignoresFormatting() {
		assertEquals(List.of(), check("assertThat(order.total()).isEqualTo(expected);",
				"// toplam\n\t\tassertThat(order.total())\n\t\t\t\t.isEqualTo(expected);"));
	}
}
