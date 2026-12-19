package it.pewpewmf.platform.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import it.pewpewmf.platform.model.Attrezzatura;
import it.pewpewmf.platform.model.SessioneGioco;
import it.pewpewmf.platform.repository.PrenotazioneRepository;
import it.pewpewmf.platform.repository.SessioneGiocoRepository;
import jakarta.persistence.EntityManager;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

/**
 * TC_3 - Calcolo del preventivo di una prenotazione.
 * Unit test di {@link PrenotazioneService#calcolaPreventivo(Long, boolean, java.util.Collection)}:
 * repository, EntityManager e UtenteService sono sostituiti da mock.
 */
@ExtendWith(MockitoExtension.class)
class PrenotazioneServiceTest {

    @Mock
    private PrenotazioneRepository prenotazioneRepository;

    @Mock
    private SessioneGiocoRepository sessioneRepository;

    @Mock
    private UtenteService utenteService;

    @Mock
    private EntityManager entityManager;

    private PrenotazioneService prenotazioneService;

    @BeforeEach
    void setUp() {
        prenotazioneService = new PrenotazioneService(prenotazioneRepository, sessioneRepository,
                utenteService, entityManager);
    }

    private SessioneGioco sessione(LocalDateTime inizio, int postiDisponibili) {
        SessioneGioco s = new SessioneGioco();
        s.setId(1L);
        s.setTitolo("Operazione Alba");
        s.setDataOraInizio(inizio);
        s.setPrezzoBaseSessione(new BigDecimal("25.00"));
        s.setPostiTotali(20);
        s.setPostiDisponibili(postiDisponibili);
        return s;
    }

    private SessioneGioco sessioneDisponibile() {
        return sessione(LocalDateTime.now().plusDays(7), 10);
    }

    private Attrezzatura attrezzatura(long id, String prezzo, int disponibilitaNoleggio, boolean archiviata) {
        Attrezzatura a = new Attrezzatura();
        a.setId(id);
        a.setNome("Fucile M4 #" + id);
        a.setPrezzoNoleggioSessione(new BigDecimal(prezzo));
        a.setDisponibilitaNoleggio(disponibilitaNoleggio);
        a.setArchiviato(archiviata);
        return a;
    }

    @Test
    @DisplayName("TC_3_1: sessione disponibile, senza noleggio -> preventivo = prezzo base")
    void preventivoSenzaNoleggio() {
        when(sessioneRepository.findById(1L)).thenReturn(Optional.of(sessioneDisponibile()));

        BigDecimal totale = prenotazioneService.calcolaPreventivo(1L, false, null);

        assertEquals(new BigDecimal("25.00"), totale);
        verifyNoInteractions(entityManager);
    }

    @Test
    @DisplayName("TC_3_2: noleggio richiesto ma nessuna attrezzatura selezionata -> prezzo base")
    void preventivoNoleggioListaVuota() {
        when(sessioneRepository.findById(1L)).thenReturn(Optional.of(sessioneDisponibile()));

        BigDecimal totale = prenotazioneService.calcolaPreventivo(1L, true, List.of());

        assertEquals(new BigDecimal("25.00"), totale);
        verifyNoInteractions(entityManager);
    }

    @Test
    @DisplayName("TC_3_3: attrezzature indicate ma noleggio non richiesto -> attrezzature ignorate")
    void preventivoAttrezzatureIgnorateSenzaNoleggio() {
        when(sessioneRepository.findById(1L)).thenReturn(Optional.of(sessioneDisponibile()));

        BigDecimal totale = prenotazioneService.calcolaPreventivo(1L, false, List.of(1L, 2L));

        assertEquals(new BigDecimal("25.00"), totale);
        verifyNoInteractions(entityManager);
    }

    @Test
    @DisplayName("TC_3_4: noleggio di due attrezzature valide -> prezzo base + prezzi noleggio")
    void preventivoConDueAttrezzature() {
        when(sessioneRepository.findById(1L)).thenReturn(Optional.of(sessioneDisponibile()));
        when(entityManager.find(Attrezzatura.class, 1L)).thenReturn(attrezzatura(1L, "10.00", 3, false));
        when(entityManager.find(Attrezzatura.class, 2L)).thenReturn(attrezzatura(2L, "5.50", 1, false));

        BigDecimal totale = prenotazioneService.calcolaPreventivo(1L, true, List.of(2L, 1L));

        assertEquals(new BigDecimal("40.50"), totale);
    }

    @Test
    @DisplayName("TC_3_5: stessa attrezzatura indicata due volte -> conteggiata una sola volta")
    void preventivoIdDuplicati() {
        when(sessioneRepository.findById(1L)).thenReturn(Optional.of(sessioneDisponibile()));
        when(entityManager.find(Attrezzatura.class, 1L)).thenReturn(attrezzatura(1L, "10.00", 3, false));

        BigDecimal totale = prenotazioneService.calcolaPreventivo(1L, true, List.of(1L, 1L));

        assertEquals(new BigDecimal("35.00"), totale);
    }

    @Test
    @DisplayName("TC_3_6: sessione non presente nel DB -> errore 'Sessione non trovata'")
    void preventivoSessioneInesistente() {
        when(sessioneRepository.findById(99L)).thenReturn(Optional.empty());

        BusinessException ex = assertThrows(BusinessException.class,
                () -> prenotazioneService.calcolaPreventivo(99L, false, null));
        assertEquals("Sessione non trovata", ex.getMessage());
    }

    @Test
    @DisplayName("TC_3_7: sessione già iniziata/passata -> errore 'Sessione non disponibile'")
    void preventivoSessionePassata() {
        when(sessioneRepository.findById(1L))
                .thenReturn(Optional.of(sessione(LocalDateTime.now().minusHours(1), 10)));

        BusinessException ex = assertThrows(BusinessException.class,
                () -> prenotazioneService.calcolaPreventivo(1L, false, null));
        assertEquals("Sessione non disponibile", ex.getMessage());
    }

    @Test
    @DisplayName("TC_3_8: sessione senza posti disponibili -> errore 'Sessione non disponibile'")
    void preventivoSessioneSenzaPosti() {
        when(sessioneRepository.findById(1L))
                .thenReturn(Optional.of(sessione(LocalDateTime.now().plusDays(7), 0)));

        BusinessException ex = assertThrows(BusinessException.class,
                () -> prenotazioneService.calcolaPreventivo(1L, false, null));
        assertEquals("Sessione non disponibile", ex.getMessage());
    }

    @Test
    @DisplayName("TC_3_9: attrezzatura non presente nel DB -> errore 'Attrezzatura non trovata'")
    void preventivoAttrezzaturaInesistente() {
        when(sessioneRepository.findById(1L)).thenReturn(Optional.of(sessioneDisponibile()));
        when(entityManager.find(Attrezzatura.class, 7L)).thenReturn(null);

        BusinessException ex = assertThrows(BusinessException.class,
                () -> prenotazioneService.calcolaPreventivo(1L, true, List.of(7L)));
        assertEquals("Attrezzatura non trovata", ex.getMessage());
    }

    @Test
    @DisplayName("TC_3_10: attrezzatura archiviata -> errore 'Attrezzatura non trovata'")
    void preventivoAttrezzaturaArchiviata() {
        when(sessioneRepository.findById(1L)).thenReturn(Optional.of(sessioneDisponibile()));
        when(entityManager.find(Attrezzatura.class, 1L)).thenReturn(attrezzatura(1L, "10.00", 3, true));

        BusinessException ex = assertThrows(BusinessException.class,
                () -> prenotazioneService.calcolaPreventivo(1L, true, List.of(1L)));
        assertEquals("Attrezzatura non trovata", ex.getMessage());
    }

    @Test
    @DisplayName("TC_3_11: attrezzatura senza disponibilità a noleggio -> errore 'Noleggio esaurito'")
    void preventivoNoleggioEsaurito() {
        when(sessioneRepository.findById(1L)).thenReturn(Optional.of(sessioneDisponibile()));
        when(entityManager.find(Attrezzatura.class, 1L)).thenReturn(attrezzatura(1L, "10.00", 0, false));

        BusinessException ex = assertThrows(BusinessException.class,
                () -> prenotazioneService.calcolaPreventivo(1L, true, List.of(1L)));
        assertEquals("Noleggio esaurito per Fucile M4 #1", ex.getMessage());
    }

    @Test
    @DisplayName("TC_3_12: lista attrezzature con id nullo -> errore 'Attrezzatura non valida'")
    void preventivoIdAttrezzaturaNull() {
        when(sessioneRepository.findById(1L)).thenReturn(Optional.of(sessioneDisponibile()));

        BusinessException ex = assertThrows(BusinessException.class,
                () -> prenotazioneService.calcolaPreventivo(1L, true, Arrays.asList(1L, null)));
        assertEquals("Attrezzatura non valida", ex.getMessage());
        verifyNoInteractions(entityManager);
    }
}
