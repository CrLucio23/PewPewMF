package it.pewpewmf.platform.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import it.pewpewmf.platform.model.Attrezzatura;
import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockHttpSession;

/**
 * TC_2 - Aggiunta al carrello.
 * Unit test di {@link CarrelloService#aggiungi(jakarta.servlet.http.HttpSession, Long, int)}:
 * AttrezzaturaService e OrdineService sono mock, la sessione HTTP è una MockHttpSession.
 */
@ExtendWith(MockitoExtension.class)
class CarrelloServiceTest {

    private static final String MSG_NON_VALIDI = "Articolo o quantità non validi";

    @Mock
    private AttrezzaturaService attrezzaturaService;

    @Mock
    private OrdineService ordineService;

    private CarrelloService carrelloService;
    private MockHttpSession sessione;

    @BeforeEach
    void setUp() {
        carrelloService = new CarrelloService(attrezzaturaService, ordineService);
        sessione = new MockHttpSession();
    }

    private Attrezzatura articolo(long id, int disponibilita, boolean archiviato) {
        Attrezzatura a = new Attrezzatura();
        a.setId(id);
        a.setNome("Giubbotto tattico");
        a.setPrezzoAcquisto(new BigDecimal("49.90"));
        a.setDisponibilitaVendita(disponibilita);
        a.setArchiviato(archiviato);
        return a;
    }

    @SuppressWarnings("unchecked")
    private Map<Long, Integer> carrello() {
        return (Map<Long, Integer>) sessione.getAttribute("carrello");
    }

    @Test
    @DisplayName("TC_2_1: carrello vuoto, articolo disponibile -> articolo aggiunto con la quantità richiesta")
    void aggiungiACarrelloVuoto() {
        when(attrezzaturaService.getAttrezzatura(1L)).thenReturn(articolo(1L, 10, false));

        carrelloService.aggiungi(sessione, 1L, 2);

        assertEquals(Map.of(1L, 2), carrello());
    }

    @Test
    @DisplayName("TC_2_2: articolo già nel carrello -> le quantità vengono sommate")
    void aggiungiArticoloGiaPresente() {
        sessione.setAttribute("carrello", new LinkedHashMap<>(Map.of(1L, 3)));
        when(attrezzaturaService.getAttrezzatura(1L)).thenReturn(articolo(1L, 10, false));

        carrelloService.aggiungi(sessione, 1L, 2);

        assertEquals(5, carrello().get(1L));
    }

    @Test
    @DisplayName("TC_2_3: quantità uguale alla disponibilità (caso limite) -> aggiunta consentita")
    void aggiungiQuantitaUgualeDisponibilita() {
        when(attrezzaturaService.getAttrezzatura(1L)).thenReturn(articolo(1L, 10, false));

        carrelloService.aggiungi(sessione, 1L, 10);

        assertEquals(10, carrello().get(1L));
    }

    @Test
    @DisplayName("TC_2_4: quantità superiore alla disponibilità -> errore, carrello invariato")
    void aggiungiQuantitaSuperioreDisponibilita() {
        when(attrezzaturaService.getAttrezzatura(1L)).thenReturn(articolo(1L, 10, false));

        BusinessException ex = assertThrows(BusinessException.class,
                () -> carrelloService.aggiungi(sessione, 1L, 11));
        assertEquals("Disponibilità insufficiente per Giubbotto tattico", ex.getMessage());
        assertNull(carrello());
    }

    @Test
    @DisplayName("TC_2_5: quantità già nel carrello + nuova quantità oltre la disponibilità -> errore")
    void aggiungiSommaOltreDisponibilita() {
        sessione.setAttribute("carrello", new LinkedHashMap<>(Map.of(1L, 8)));
        when(attrezzaturaService.getAttrezzatura(1L)).thenReturn(articolo(1L, 10, false));

        BusinessException ex = assertThrows(BusinessException.class,
                () -> carrelloService.aggiungi(sessione, 1L, 3));
        assertEquals("Disponibilità insufficiente per Giubbotto tattico", ex.getMessage());
        assertEquals(8, carrello().get(1L));
    }

    @Test
    @DisplayName("TC_2_6: id articolo assente (null) -> errore input non valido")
    void aggiungiIdNull() {
        BusinessException ex = assertThrows(BusinessException.class,
                () -> carrelloService.aggiungi(sessione, null, 1));
        assertEquals(MSG_NON_VALIDI, ex.getMessage());
        verifyNoInteractions(attrezzaturaService);
    }

    @ParameterizedTest(name = "TC_2_7: id articolo = {0} -> errore input non valido")
    @ValueSource(longs = {0L, -1L})
    void aggiungiIdNonPositivo(long id) {
        BusinessException ex = assertThrows(BusinessException.class,
                () -> carrelloService.aggiungi(sessione, id, 1));
        assertEquals(MSG_NON_VALIDI, ex.getMessage());
        verifyNoInteractions(attrezzaturaService);
    }

    @ParameterizedTest(name = "TC_2_8: quantità = {0} -> errore input non valido")
    @ValueSource(ints = {0, -3})
    void aggiungiQuantitaNonPositiva(int quantita) {
        BusinessException ex = assertThrows(BusinessException.class,
                () -> carrelloService.aggiungi(sessione, 1L, quantita));
        assertEquals(MSG_NON_VALIDI, ex.getMessage());
        verifyNoInteractions(attrezzaturaService);
    }

    @Test
    @DisplayName("TC_2_9: articolo archiviato (rimosso dal catalogo) -> errore")
    void aggiungiArticoloArchiviato() {
        when(attrezzaturaService.getAttrezzatura(1L)).thenReturn(articolo(1L, 10, true));

        BusinessException ex = assertThrows(BusinessException.class,
                () -> carrelloService.aggiungi(sessione, 1L, 1));
        assertEquals("Prodotto rimosso dal catalogo.", ex.getMessage());
        assertNull(carrello());
    }

    @Test
    @DisplayName("TC_2_10: articolo non presente nel DB -> errore 'Attrezzatura non trovata'")
    void aggiungiArticoloInesistente() {
        when(attrezzaturaService.getAttrezzatura(99L))
                .thenThrow(new BusinessException("Attrezzatura non trovata"));

        BusinessException ex = assertThrows(BusinessException.class,
                () -> carrelloService.aggiungi(sessione, 99L, 1));
        assertEquals("Attrezzatura non trovata", ex.getMessage());
        assertNull(carrello());
    }

    @Test
    @DisplayName("TC_2_11: carrello in sessione corrotto -> errore 'Carrello non valido'")
    void aggiungiConCarrelloCorrotto() {
        sessione.setAttribute("carrello", "non-una-mappa");
        when(attrezzaturaService.getAttrezzatura(1L)).thenReturn(articolo(1L, 10, false));

        BusinessException ex = assertThrows(BusinessException.class,
                () -> carrelloService.aggiungi(sessione, 1L, 1));
        assertEquals("Carrello non valido", ex.getMessage());
    }
}
