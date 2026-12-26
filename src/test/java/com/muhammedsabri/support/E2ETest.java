// P-12.1 – Selenium testlerinin ortak hazırlığı: Chrome, beklemeler, test verisi, kırılan testin ekran görüntüsü
package com.muhammedsabri.support;

import static org.junit.jupiter.api.Assertions.assertNotNull;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.extension.AfterTestExecutionCallback;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.openqa.selenium.By;
import org.openqa.selenium.JavascriptExecutor;
import org.openqa.selenium.Keys;
import org.openqa.selenium.OutputType;
import org.openqa.selenium.TakesScreenshot;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.chrome.ChromeDriver;
import org.openqa.selenium.chrome.ChromeOptions;
import org.openqa.selenium.interactions.Actions;
import org.openqa.selenium.logging.LogEntry;
import org.openqa.selenium.logging.LogType;
import org.openqa.selenium.support.ui.ExpectedConditions;
import org.openqa.selenium.support.ui.Select;
import org.openqa.selenium.support.ui.WebDriverWait;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;

import com.muhammedsabri.config.MutableClock;
import com.muhammedsabri.model.RoleName;
import com.muhammedsabri.service.IPriceService;
import com.muhammedsabri.service.IUserService;
import com.muhammedsabri.starter.BorsaligWebApplication;

// Uygulama boş bir portta gerçekten açılır, Chrome ona kullanıcı gibi bağlanır.
// Kullanıcı, saat ve fiyat servislerle hazırlanır; denenen her şey tarayıcıda yapılır ve ekrandan okunur.
@Tag("e2e")
@ActiveProfiles("test")
@Import(TestcontainersConfiguration.class)
@SpringBootTest(classes = BorsaligWebApplication.class, webEnvironment = WebEnvironment.RANDOM_PORT)
public abstract class E2ETest {

	protected static final String PASSWORD = "dogru-sifre";

	// Pazartesi, BIST yeni açıldı. Sonuç testin çalıştığı güne bağlı olmaz (NFR-TST-02).
	protected static final LocalDateTime START = LocalDateTime.of(2026, 12, 21, 10, 0);

	// -De2e.show=true: Chrome görünür açılır ve adımlar yavaşlar. Sadece izlemek için.
	private static final boolean SHOW = Boolean.getBoolean("e2e.show");

	private static final Path EVIDENCE = Path.of("target", "e2e");
	private static final AtomicInteger SEQ = new AtomicInteger();

	protected WebDriver driver;
	protected WebDriverWait wait;

	@Autowired
	protected MutableClock clock;
	@Autowired
	private IUserService userService;
	@Autowired
	private IPriceService priceService;
	@LocalServerPort
	private int port;

	// Test metodu biter bitmez, tearDown Chrome'u kapatmadan önce çalışır.
	@RegisterExtension
	protected final AfterTestExecutionCallback evidence = context -> {
		if (context.getExecutionException().isPresent()) {
			saveEvidence(context.getRequiredTestClass().getSimpleName() + "-" + context.getRequiredTestMethod().getName());
		}
	};

	// React'i test komutu derlemez. Atlamak yerine kırılır: atlanan test yeşil görünürdü.
	@BeforeAll
	static void pagesMustExist() {
		assertNotNull(E2ETest.class.getResource("/static/index.html"),
				"React arayüzü yok, önce ./mvnw package \"-DskipTests\" çalıştır");
	}

	@BeforeEach
	void setUp() {
		clock.set(START);

		ChromeOptions options = new ChromeOptions();
		if (SHOW) {
			options.addArguments("--start-maximized");
		} else {
			options.addArguments("--headless=new");
			options.addArguments("--window-size=1920,1080");
		}
		options.addArguments("--disable-gpu");
		options.addArguments("--no-sandbox");
		options.addArguments("--disable-dev-shm-usage");

		driver = new ChromeDriver(options);
		wait = new WebDriverWait(driver, Duration.ofSeconds(10));
		open("/");
	}

	@AfterEach
	void tearDown() {
		if (driver != null) {
			slowMotion();
			driver.quit();
		}
	}

	// ---- Test verisi ----

	// Her test kendi kullanıcılarını açar, bu yüzden testler birbirini etkilemez. Dönen değer e-postadır.
	protected String createUser(String displayName, RoleName role) {
		String email = newEmail();
		userService.createUser(email, PASSWORD, displayName, role);
		return email;
	}

	protected static String newEmail() {
		return "e2e" + SEQ.incrementAndGet() + "@test.local";
	}

	protected void setPrice(String symbol, String price) {
		priceService.setPrice(symbol, new BigDecimal(price));
	}

	// ---- Tarayıcı ----

	protected void open(String path) {
		slowMotion();
		driver.get(address(path));
	}

	protected void waitForPage(String path) {
		wait.until(ExpectedConditions.urlToBe(address(path)));
	}

	protected void click(String testId) {
		slowMotion();
		wait.until(ExpectedConditions.elementToBeClickable(byTestId(testId))).click();
	}

	// Kutuda yazı varsa seçilip üstüne yazılır. clear() kullanılmaz: React değerin silindiğini fark etmez.
	protected void type(String testId, String text) {
		slowMotion();
		find(testId).sendKeys(Keys.chord(Keys.CONTROL, "a"), text);
	}

	// Kutu, seçenekleri yüklenmeden görünür: önce aranan seçeneğin gelmesi beklenir.
	protected void select(String testId, String option) {
		slowMotion();
		wait.until(ExpectedConditions.textToBePresentInElementLocated(byTestId(testId), option));
		new Select(find(testId)).selectByVisibleText(option);
	}

	// Tarih tuşla yazılmaz: 22122026, Türkçe Chrome'da 22 Aralık, İngilizce Chrome'da 21 Şubat olur.
	protected void setDate(String testId, LocalDate date) {
		slowMotion();
		((JavascriptExecutor) driver).executeScript("""
				const [input, value] = arguments;
				Object.getOwnPropertyDescriptor(HTMLInputElement.prototype, 'value').set.call(input, value);
				input.dispatchEvent(new Event('input', { bubbles: true }));
				""", find(testId), date.toString());
	}

	protected String text(String testId) {
		return find(testId).getText();
	}

	// Yazı sonradan değişecekse: istenen yazı gelene kadar bekler.
	protected void waitForText(String testId, String text) {
		wait.until(ExpectedConditions.textToBe(byTestId(testId), text));
	}

	// Beklemez. "Yok" demeden önce sayfanın yüklendiği başka bir elemanla görülmüş olmalı.
	protected boolean exists(String testId) {
		return !driver.findElements(byTestId(testId)).isEmpty();
	}

	protected WebElement find(String testId) {
		return wait.until(ExpectedConditions.visibilityOfElementLocated(byTestId(testId)));
	}

	protected static By byTestId(String testId) {
		return By.cssSelector("[data-testid='" + testId + "']");
	}

	// Kaydın id'si bilinmiyorsa: order-status-17 yerine "order-status-". Test tek kayıt açtığında kullanılır.
	protected static By byTestIdPrefix(String prefix) {
		return By.cssSelector("[data-testid^='" + prefix + "']");
	}

	// Kayıt sayfasındayken çağrılır.
	protected void register(String displayName, String email, String password) {
		type("register-name", displayName);
		type("register-email", email);
		type("register-password", password);
		click("register-submit");
	}

	// Giriş sayfasındayken çağrılır.
	protected void login(String email) {
		login(email, PASSWORD);
		find("current-user");
	}

	// Sonucu beklemez: giriş reddedilecekse de kullanılır.
	protected void login(String email, String password) {
		type("login-email", email);
		type("login-password", password);
		click("login-submit");
	}

	protected void logout() {
		click("logout");
		waitForPage("/giris");
	}

	// Listede de fiyat yazdığı için varlığın kendi sayfası açılana kadar beklenir.
	protected void openInstrument(String symbol) {
		click("nav-markets");
		click("instrument-row-" + symbol);
		waitForText("instrument-symbol", symbol);
	}

	// ---- İç işler ----

	private String address(String path) {
		return "http://localhost:" + port + path;
	}

	private void slowMotion() {
		if (SHOW) {
			new Actions(driver).pause(Duration.ofSeconds(1)).perform();
		}
	}

	private void saveEvidence(String name) throws IOException {
		Files.createDirectories(EVIDENCE);
		Files.write(EVIDENCE.resolve(name + ".png"), ((TakesScreenshot) driver).getScreenshotAs(OutputType.BYTES));

		List<String> console = driver.manage().logs().get(LogType.BROWSER).getAll().stream().map(LogEntry::toString).toList();
		Files.writeString(EVIDENCE.resolve(name + ".txt"),
				"Adres: " + driver.getCurrentUrl() + "\nTarayıcı konsolu:\n" + String.join("\n", console) + "\n");
	}
}
