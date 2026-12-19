package it.pewpewmf.platform.system;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.TestInfo;
import org.openqa.selenium.By;
import org.openqa.selenium.JavascriptExecutor;
import org.openqa.selenium.OutputType;
import org.openqa.selenium.TakesScreenshot;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.chrome.ChromeDriver;
import org.openqa.selenium.chrome.ChromeOptions;
import org.openqa.selenium.support.ui.ExpectedConditions;
import org.openqa.selenium.support.ui.WebDriverWait;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

/**
 * Base dei test di sistema: avvia l'applicazione completa su Tomcat e PostgreSQL
 * e la usa da Chrome tramite Selenium WebDriver.
 *
 * <p>Il database viene ricreato a ogni esecuzione (create-drop), quindi NON deve essere
 * quello di sviluppo. Di default si usa "pewpewmf_test", da creare una sola volta con
 * {@code CREATE DATABASE pewpewmf_test;}. L'URL si può cambiare con PEWPEW_TEST_DB_URL.
 *
 * <p>Esecuzione: {@code mvn clean test -Dtest=*SystemIT}
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
abstract class SystemTestBase {

    private static final Path SCREENSHOTS = Path.of("target", "system-test-screenshots");

    @LocalServerPort
    private int porta;

    @Autowired
    protected JdbcTemplate db;

    protected WebDriver driver;
    protected WebDriverWait attesa;

    @DynamicPropertySource
    static void databaseDiTest(DynamicPropertyRegistry registry) {
        String url = System.getenv().getOrDefault("PEWPEW_TEST_DB_URL",
                "jdbc:postgresql://localhost:5432/pewpewmf_test");
        if (!url.matches(".*/[^/?]*test[^/?]*(\\?.*)?")) {
            throw new IllegalStateException("Il nome del database dei test deve contenere 'test': " + url);
        }
        registry.add("spring.datasource.url", () -> url);
        registry.add("spring.jpa.hibernate.ddl-auto", () -> "create-drop");
        registry.add("spring.jpa.show-sql", () -> "false");
        registry.add("pewpew.smtp.host", () -> "");
    }

    @BeforeEach
    void apriBrowser() {
        ChromeOptions opzioni = new ChromeOptions();
        opzioni.addArguments("--headless=new", "--window-size=1400,1000", "--lang=it");
        opzioni.setExperimentalOption("prefs", Map.of(
                "credentials_enable_service", false,
                "profile.password_manager_leak_detection", false));
        driver = new ChromeDriver(opzioni);
        attesa = new WebDriverWait(driver, Duration.ofSeconds(10));
    }

    /** Salva uno screenshot e il comportamento osservato, usati come evidenza nel Test Report. */
    @AfterEach
    void chiudiBrowser(TestInfo info) throws Exception {
        if (driver == null) return;
        try {
            String id = info.getDisplayName().split(":")[0];
            Files.createDirectories(SCREENSHOTS);
            Files.write(SCREENSHOTS.resolve(id + ".png"),
                    ((TakesScreenshot) driver).getScreenshotAs(OutputType.BYTES));
            System.out.println("OSSERVATO " + id + " | " + percorso() + " | " + messaggi());
        } finally {
            driver.quit();
        }
    }

    protected void apri(String percorso) {
        driver.get("http://localhost:" + porta + percorso);
    }

    /** Percorso e query della pagina corrente, senza host e porta. */
    protected String percorso() {
        return driver.getCurrentUrl().replaceFirst("^https?://[^/]+", "").replaceFirst(";jsessionid=[^?#]*", "");
    }

    protected WebElement elemento(String css) {
        return attesa.until(ExpectedConditions.presenceOfElementLocated(By.cssSelector(css)));
    }

    protected void clicca(String css) {
        WebElement e = elemento(css);
        ((JavascriptExecutor) driver).executeScript(
                "arguments[0].scrollIntoView({block:'center', behavior:'instant'})", e);
        attesa.until(ExpectedConditions.elementToBeClickable(e)).click();
    }

    protected void scrivi(String css, String valore) {
        WebElement e = elemento(css);
        e.clear();
        e.sendKeys(valore);
    }

    /** Invia il form e attende che la nuova pagina sostituisca quella corrente. */
    protected void inviaEAttendi(String cssPulsante) {
        WebElement vecchiaPagina = elemento("html");
        clicca(cssPulsante);
        attesa.until(ExpectedConditions.stalenessOf(vecchiaPagina));
        elemento("main");
    }

    /** Verifica che il browser blocchi l'invio segnalando il campo indicato come non valido. */
    protected void inviaEVerificaBlocco(String cssPulsante, String cssCampo) {
        String prima = percorso();
        clicca(cssPulsante);
        WebElement campo = elemento(cssCampo);
        assertTrue(driver.findElements(By.cssSelector(cssCampo + ":invalid")).size() == 1,
                "il campo " + cssCampo + " deve essere segnalato come non valido");
        assertTrue(!campo.getDomProperty("validationMessage").isBlank(), "deve comparire un messaggio");
        assertTrue(prima.equals(percorso()), "il form non deve essere inviato");
    }

    protected List<String> messaggi() {
        return driver.findElements(By.cssSelector("[role=alert], [role=status]")).stream()
                .map(WebElement::getText).map(t -> t.replace("\n", " ")).toList();
    }

    protected void verificaMessaggio(String atteso) {
        assertTrue(messaggi().stream().anyMatch(m -> m.contains(atteso)),
                "messaggio atteso \"" + atteso + "\", mostrati " + messaggi());
    }

    /** Accede con il cliente di prova creato dal DataSeeder. */
    protected void accediComeCliente() {
        accedi("operator", "password");
        assertTrue(percorso().startsWith("/account"), "login del cliente di prova non riuscito: " + percorso());
    }

    protected void accedi(String username, String password) {
        apri("/login");
        scrivi("#username", username);
        scrivi("#password", password);
        inviaEAttendi("form.stack-form button[type=submit]");
    }
}
