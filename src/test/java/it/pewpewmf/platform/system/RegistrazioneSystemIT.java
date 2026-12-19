package it.pewpewmf.platform.system;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.openqa.selenium.By;

/**
 * TS_1 - Registrazione account (RF_GAC_1, UC_GAC_1, SC_GAC_1).
 * Gli oracoli derivano dal RAD: un test rosso indica una differenza tra sistema e requisiti.
 */
class RegistrazioneSystemIT extends SystemTestBase {

    private static final String INVIA = "form.stack-form button[type=submit]";
    private int utentiPrima;

    @BeforeEach
    void contaUtenti() {
        utentiPrima = utenti();
    }

    private int utenti() {
        return db.queryForObject("select count(*) from utente", Integer.class);
    }

    private void compila(String nome, String cognome, String username, String email, String password) {
        apri("/registrazione");
        scrivi("#nome", nome);
        scrivi("#cognome", cognome);
        scrivi("#username", username);
        scrivi("#email", email);
        scrivi("#password", password);
        scrivi("#confermaPassword", password);
    }

    private void verificaRifiuto() {
        assertEquals("/registrazione", percorso());
        assertEquals(utentiPrima, utenti(), "non deve essere creato alcun account");
    }

    @Test
    @DisplayName("TS_1_1: dati validi -> account creato e utente sulla pagina personale")
    void datiValidi() {
        compila("Pippo", "Verdi", "pippo.verdi", "pippo.verdi@example.com", "Password00@");
        inviaEAttendi(INVIA);
        assertAll(
                () -> assertEquals(utentiPrima + 1, utenti(), "account creato"),
                () -> verificaMessaggio("Registrazione completata"),
                () -> assertTrue(percorso().startsWith("/account"),
                        "SC_GAC_1 richiede la pagina personale, il sistema mostra " + percorso()));
    }

    @Test
    @DisplayName("TS_1_2: password di 8 caratteri (caso limite) -> account creato e utilizzabile")
    void passwordLunghezzaMinima() {
        compila("Anna", "Neri", "anna.neri", "anna.neri@example.com", "Passw0r@");
        inviaEAttendi(INVIA);
        assertEquals(utentiPrima + 1, utenti());
        driver.manage().deleteAllCookies();
        accedi("anna.neri", "Passw0r@");
        assertTrue(percorso().startsWith("/account"), "il nuovo utente deve poter accedere");
    }

    @Test
    @DisplayName("TS_1_3: nome e cognome vuoti -> registrazione rifiutata")
    void nomeECognomeVuoti() {
        compila("", "", "senza.nome", "senza.nome@example.com", "Password00@");
        inviaEVerificaBlocco(INVIA, "#nome");
        assertFalse(driver.findElements(By.cssSelector("#cognome:invalid")).isEmpty());
        verificaRifiuto();
    }

    @Test
    @DisplayName("TS_1_4: username vuoto -> campo segnalato, nessun account")
    void usernameVuoto() {
        compila("Pippo", "Verdi", "", "vuoto@example.com", "Password00@");
        inviaEVerificaBlocco(INVIA, "#username");
        verificaRifiuto();
    }

    @Test
    @DisplayName("TS_1_5: username di soli spazi -> campo errato evidenziato, nessun account")
    void usernameSoliSpazi() {
        compila("Pippo", "Verdi", "   ", "spazi@example.com", "Password00@");
        inviaEAttendi(INVIA);
        verificaRifiuto();
        assertEquals("true", elemento("#username").getDomAttribute("aria-invalid"), "campo evidenziato");
        verificaMessaggio("Inserisci lo username");
    }

    @Test
    @DisplayName("TS_1_6: username già presente -> errore, nessun account")
    void usernameGiaPresente() {
        compila("Marco", "Rossi", "operator", "altra.email@example.com", "Password00@");
        inviaEAttendi(INVIA);
        verificaRifiuto();
        verificaMessaggio("Username o email già utilizzati");
    }

    @Test
    @DisplayName("TS_1_7: email in formato non valido -> campo segnalato, nessun account")
    void emailNonValida() {
        compila("Pippo", "Verdi", "email.errata", "pippo.example.com", "Password00@");
        inviaEVerificaBlocco(INVIA, "#email");
        verificaRifiuto();
    }

    @Test
    @DisplayName("TS_1_8: email già presente -> errore, nessun account")
    void emailGiaPresente() {
        compila("Marco", "Rossi", "altro.utente", "operator@pewpewmf.example", "Password00@");
        inviaEAttendi(INVIA);
        verificaRifiuto();
        verificaMessaggio("Username o email già utilizzati");
    }

    @Test
    @DisplayName("TS_1_9: password di 7 caratteri -> campo segnalato, nessun account")
    void passwordTroppoCorta() {
        compila("Pippo", "Verdi", "pass.corta", "pass.corta@example.com", "Passw0@");
        inviaEVerificaBlocco(INVIA, "#password");
        verificaRifiuto();
    }

    @Test
    @DisplayName("TS_1_10: password oltre 72 byte -> errore, nessun account")
    void passwordTroppoLunga() {
        compila("Pippo", "Verdi", "pass.lunga", "pass.lunga@example.com", "è".repeat(40));
        inviaEAttendi(INVIA);
        verificaRifiuto();
        verificaMessaggio("La password deve occupare al massimo 72 byte UTF-8");
    }

    @Test
    @DisplayName("TS_1_11: conferma password diversa -> errore di mancata corrispondenza")
    void confermaPasswordDiversa() {
        compila("Pippo", "Verdi", "conferma.errata", "conferma.errata@example.com", "Password00@");
        scrivi("#confermaPassword", "Password11@");
        inviaEAttendi(INVIA);
        verificaRifiuto();
        verificaMessaggio("Le password non coincidono");
    }
}
