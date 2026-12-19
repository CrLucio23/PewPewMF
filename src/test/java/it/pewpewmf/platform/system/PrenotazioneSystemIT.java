package it.pewpewmf.platform.system;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** TS_3 - Prenotazione di una sessione di gioco, con o senza noleggio. */
class PrenotazioneSystemIT extends SystemTestBase {

    private static final String TITOLO = "Addestramento Reclute";
    private static final String CONFERMA = "#booking-form button[type=submit]";
    private Long sessione;
    private Long casco;
    private Long maschera;

    @BeforeEach
    void preparaDati() {
        db.update("delete from prenotazione_prezzi_noleggio");
        db.update("delete from prenotazione_noleggio_attrezzatura");
        db.update("delete from prenotazione");
        sessione = db.queryForObject("select id from sessione_gioco where titolo = ?", Long.class, TITOLO);
        casco = articolo("TESTA-001");
        maschera = articolo("TESTA-002");
        posti(12);
        noleggio(casco, 16);
        noleggio(maschera, 24);
    }

    private Long articolo(String sku) {
        return db.queryForObject("select id from attrezzatura where codice_sku = ?", Long.class, sku);
    }

    private void posti(int n) {
        db.update("update sessione_gioco set posti_disponibili = ? where id = ?", n, sessione);
    }

    private int posti() {
        return db.queryForObject("select posti_disponibili from sessione_gioco where id = ?", Integer.class, sessione);
    }

    private void noleggio(Long id, int n) {
        db.update("update attrezzatura set disponibilita_noleggio = ? where id = ?", n, id);
    }

    private int noleggio(Long id) {
        return db.queryForObject("select disponibilita_noleggio from attrezzatura where id = ?", Integer.class, id);
    }

    private int prenotazioni() {
        return db.queryForObject("select count(*) from prenotazione", Integer.class);
    }

    private void apriConfigurazione() {
        apri("/prenotazioni/sessione/" + sessione);
    }

    private void verificaConfermata(String totale, int postiAttesi) {
        assertTrue(percorso().startsWith("/account?prenotazioneSuccess"), percorso());
        verificaMessaggio("Prenotazione confermata.");
        assertEquals(1, prenotazioni());
        assertEquals(postiAttesi, posti());
        String scheda = elemento("#prenotazioni .history-card").getDomProperty("textContent");
        assertTrue(scheda.contains(TITOLO) && scheda.contains("CONFERMATA") && scheda.contains(totale), scheda);
    }

    @Test
    @DisplayName("TS_3_1: attrezzatura propria -> prenotazione confermata alla quota base")
    void attrezzaturaPropria() {
        accediComeCliente();
        apriConfigurazione();
        assertEquals("20,00 €", totaleMostrato());
        inviaEAttendi(CONFERMA);
        verificaConfermata("20,00 €", 11);
    }

    private String totaleMostrato() {
        return elemento("#booking-total").getText().replace('\u00a0', ' ');
    }

    @Test
    @DisplayName("TS_3_2: noleggio di due articoli -> totale con noleggio e scorte aggiornate")
    void noleggioDueArticoli() {
        accediComeCliente();
        apriConfigurazione();
        clicca("label[for=rent-equipment]");
        clicca("label[for=rental-" + casco + "]");
        clicca("label[for=rental-" + maschera + "]");
        assertEquals("33,00 €", totaleMostrato());
        inviaEAttendi(CONFERMA);
        verificaConfermata("33,00 €", 11);
        assertEquals(15, noleggio(casco));
        assertEquals(23, noleggio(maschera));
    }

    @Test
    @DisplayName("TS_3_3: noleggio senza articoli selezionati -> prenotazione alla quota base")
    void noleggioSenzaArticoli() {
        accediComeCliente();
        apriConfigurazione();
        clicca("label[for=rent-equipment]");
        assertEquals("20,00 €", totaleMostrato());
        inviaEAttendi(CONFERMA);
        verificaConfermata("20,00 €", 11);
    }

    @Test
    @DisplayName("TS_3_4: ultimo posto (caso limite) -> confermata e sessione non più in elenco")
    void ultimoPosto() {
        posti(1);
        accediComeCliente();
        apriConfigurazione();
        inviaEAttendi(CONFERMA);
        verificaConfermata("20,00 €", 0);
        apri("/prenotazioni");
        assertFalse(elemento(".session-grid").getText().contains(TITOLO));
    }

    @Test
    @DisplayName("TS_3_5: sessione al completo -> non in elenco e non configurabile")
    void sessioneCompleta() {
        posti(0);
        accediComeCliente();
        apri("/prenotazioni");
        assertFalse(elemento(".session-grid").getText().contains(TITOLO));
        apriConfigurazione();
        assertEquals("/prenotazioni", percorso());
        verificaMessaggio("Sessione non disponibile");
    }

    @Test
    @DisplayName("TS_3_6: posti esauriti prima della conferma -> errore, nessuna prenotazione")
    void postiEsauritiPrimaDellaConferma() {
        accediComeCliente();
        apriConfigurazione();
        posti(0);
        inviaEAttendi(CONFERMA);
        verificaMessaggio("Sessione non disponibile");
        assertEquals(0, prenotazioni());
        assertEquals(0, posti());
    }

    @Test
    @DisplayName("TS_3_7: noleggio esaurito prima della conferma -> errore, nessuna prenotazione")
    void noleggioEsauritoPrimaDellaConferma() {
        accediComeCliente();
        apriConfigurazione();
        clicca("label[for=rent-equipment]");
        clicca("label[for=rental-" + casco + "]");
        noleggio(casco, 0);
        inviaEAttendi(CONFERMA);
        verificaMessaggio("Noleggio esaurito per Casco FAST Ballistic Replica");
        assertEquals(0, prenotazioni());
        assertEquals(12, posti());
    }

    @Test
    @DisplayName("TS_3_8: ospite -> reindirizzato al login")
    void ospite() {
        apriConfigurazione();
        assertEquals("/login", percorso());
        assertEquals(0, prenotazioni());
    }
}
