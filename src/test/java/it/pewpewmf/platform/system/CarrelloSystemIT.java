package it.pewpewmf.platform.system;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.openqa.selenium.By;

/** TS_2 - Aggiunta di un articolo al carrello dalla pagina di dettaglio. */
class CarrelloSystemIT extends SystemTestBase {

    private static final String AGGIUNGI = "form.purchase-form button[type=submit]";
    private static final String QUANTITA = "#purchase-quantity";
    private Long casco;

    @BeforeEach
    void preparaArticolo() {
        casco = db.queryForObject("select id from attrezzatura where codice_sku = 'TESTA-001'", Long.class);
        disponibilita(12);
    }

    private void disponibilita(int pezzi) {
        db.update("update attrezzatura set disponibilita_vendita = ? where id = ?", pezzi, casco);
    }

    private void apriArticolo() {
        apri("/catalogo/articolo/" + casco);
    }

    private void aggiungi(int quantita) {
        apriArticolo();
        scrivi(QUANTITA, String.valueOf(quantita));
        inviaEAttendi(AGGIUNGI);
        assertEquals("/carrello", percorso());
    }

    private void verificaCarrello(int quantita, String totale) {
        assertEquals(String.valueOf(quantita), elemento("td input[name=quantita]").getDomProperty("value"));
        assertEquals(totale, elemento(".booking-grand-total dd").getText());
    }

    private void verificaCarrelloVuoto() {
        apri("/carrello");
        assertTrue(elemento(".empty-results").getText().contains("Il carrello è vuoto."));
    }

    @Test
    @DisplayName("TS_2_1: cliente, quantità valida, carrello vuoto -> articolo aggiunto")
    void quantitaValida() {
        accediComeCliente();
        aggiungi(2);
        verificaMessaggio("Articolo aggiunto al carrello");
        verificaCarrello(2, "139,80 €");
    }

    @Test
    @DisplayName("TS_2_2: quantità uguale alla disponibilità (caso limite) -> articolo aggiunto")
    void quantitaMassima() {
        accediComeCliente();
        aggiungi(12);
        verificaMessaggio("Articolo aggiunto al carrello");
        verificaCarrello(12, "838,80 €");
    }

    @Test
    @DisplayName("TS_2_3: articolo già nel carrello -> quantità sommate")
    void articoloGiaPresente() {
        accediComeCliente();
        aggiungi(3);
        aggiungi(2);
        verificaCarrello(5, "349,50 €");
    }

    @Test
    @DisplayName("TS_2_4: somma oltre la disponibilità -> errore, carrello invariato")
    void sommaOltreDisponibilita() {
        accediComeCliente();
        aggiungi(10);
        aggiungi(3);
        verificaMessaggio("Disponibilità insufficiente per Casco FAST Ballistic Replica");
        verificaCarrello(10, "699,00 €");
    }

    @Test
    @DisplayName("TS_2_5: quantità 0 -> campo segnalato, nessuna aggiunta")
    void quantitaZero() {
        accediComeCliente();
        apriArticolo();
        scrivi(QUANTITA, "0");
        inviaEVerificaBlocco(AGGIUNGI, QUANTITA);
        verificaCarrelloVuoto();
    }

    @Test
    @DisplayName("TS_2_6: quantità oltre la disponibilità -> campo segnalato, nessuna aggiunta")
    void quantitaOltreDisponibilita() {
        accediComeCliente();
        apriArticolo();
        scrivi(QUANTITA, "13");
        inviaEVerificaBlocco(AGGIUNGI, QUANTITA);
        verificaCarrelloVuoto();
    }

    @Test
    @DisplayName("TS_2_7: quantità vuota -> campo segnalato, nessuna aggiunta")
    void quantitaVuota() {
        accediComeCliente();
        apriArticolo();
        elemento(QUANTITA).clear();
        inviaEVerificaBlocco(AGGIUNGI, QUANTITA);
        verificaCarrelloVuoto();
    }

    @Test
    @DisplayName("TS_2_8: articolo esaurito -> pulsante disabilitato e messaggio")
    void articoloEsaurito() {
        disponibilita(0);
        accediComeCliente();
        apriArticolo();
        assertFalse(elemento(AGGIUNGI).isEnabled());
        assertTrue(elemento(".purchase-panel").getText().contains("Articolo esaurito"));
        verificaCarrelloVuoto();
    }

    @Test
    @DisplayName("TS_2_9: ospite -> aggiunta non disponibile e carrello protetto dal login")
    void ospite() {
        apriArticolo();
        assertTrue(driver.findElements(By.cssSelector(AGGIUNGI)).isEmpty());
        apri("/carrello");
        assertEquals("/login", percorso());
    }
}
