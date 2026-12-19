package it.pewpewmf.platform.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import it.pewpewmf.platform.model.Utente;
import it.pewpewmf.platform.model.enums.RuoloUtente;
import it.pewpewmf.platform.repository.UtenteRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

/**
 * TC_1 - Registrazione utente.
 * Unit test di {@link UtenteService#registra(Utente)}: il repository e il
 * PasswordEncoder sono sostituiti da mock, quindi il metodo viene testato in isolamento.
 */
@ExtendWith(MockitoExtension.class)
class UtenteServiceTest {

    private static final String MSG_OBBLIGATORI = "Username, email e password sono obbligatori";
    private static final String MSG_DUPLICATO = "Username o email già utilizzati";

    @Mock
    private UtenteRepository utenteRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    private UtenteService utenteService;

    @BeforeEach
    void setUp() {
        utenteService = new UtenteService(utenteRepository, passwordEncoder);
    }

    private Utente dati(String username, String email, String password) {
        Utente u = new Utente();
        u.setNome("Mario");
        u.setCognome("Rossi");
        u.setUsername(username);
        u.setEmail(email);
        u.setPassword(password);
        return u;
    }

    @Test
    @DisplayName("TC_1_1: dati validi, username ed email liberi -> utente registrato come CLIENTE")
    void registraConDatiValidi() {
        when(utenteRepository.existsByUsername("mario.rossi")).thenReturn(false);
        when(utenteRepository.existsByEmail("mario.rossi@gmail.com")).thenReturn(false);
        when(passwordEncoder.encode("Password00@")).thenReturn("HASH");
        when(utenteRepository.saveAndFlush(any(Utente.class))).thenAnswer(inv -> inv.getArgument(0));

        Utente salvato = utenteService.registra(dati("mario.rossi", "mario.rossi@gmail.com", "Password00@"));

        ArgumentCaptor<Utente> captor = ArgumentCaptor.forClass(Utente.class);
        verify(utenteRepository).saveAndFlush(captor.capture());
        Utente u = captor.getValue();
        assertEquals("mario.rossi", u.getUsername());
        assertEquals("mario.rossi@gmail.com", u.getEmail());
        assertEquals("HASH", u.getPassword(), "la password deve essere salvata codificata");
        assertEquals(RuoloUtente.CLIENTE, u.getRuolo());
        assertNotNull(u.getDataRegistrazione());
        assertEquals(u, salvato);
    }

    @Test
    @DisplayName("TC_1_2: username ed email con spazi -> vengono salvati senza spazi")
    void registraEffettuaTrim() {
        when(utenteRepository.existsByUsername("mario.rossi")).thenReturn(false);
        when(utenteRepository.existsByEmail("mario.rossi@gmail.com")).thenReturn(false);
        when(passwordEncoder.encode("Password00@")).thenReturn("HASH");
        when(utenteRepository.saveAndFlush(any(Utente.class))).thenAnswer(inv -> inv.getArgument(0));

        Utente u = utenteService.registra(dati("  mario.rossi ", " mario.rossi@gmail.com  ", "Password00@"));

        assertEquals("mario.rossi", u.getUsername());
        assertEquals("mario.rossi@gmail.com", u.getEmail());
    }

    @Test
    @DisplayName("TC_1_3: dati assenti (null) -> errore campi obbligatori")
    void registraDatiNull() {
        BusinessException ex = assertThrows(BusinessException.class, () -> utenteService.registra(null));
        assertEquals(MSG_OBBLIGATORI, ex.getMessage());
        verifyNoInteractions(utenteRepository, passwordEncoder);
    }

    @Test
    @DisplayName("TC_1_4: username vuoto -> errore campi obbligatori")
    void registraUsernameVuoto() {
        BusinessException ex = assertThrows(BusinessException.class,
                () -> utenteService.registra(dati("   ", "mario.rossi@gmail.com", "Password00@")));
        assertEquals(MSG_OBBLIGATORI, ex.getMessage());
        verifyNoInteractions(utenteRepository, passwordEncoder);
    }

    @Test
    @DisplayName("TC_1_5: email assente -> errore campi obbligatori")
    void registraEmailNull() {
        BusinessException ex = assertThrows(BusinessException.class,
                () -> utenteService.registra(dati("mario.rossi", null, "Password00@")));
        assertEquals(MSG_OBBLIGATORI, ex.getMessage());
        verifyNoInteractions(utenteRepository, passwordEncoder);
    }

    @Test
    @DisplayName("TC_1_6: password vuota -> errore campi obbligatori")
    void registraPasswordVuota() {
        BusinessException ex = assertThrows(BusinessException.class,
                () -> utenteService.registra(dati("mario.rossi", "mario.rossi@gmail.com", "")));
        assertEquals(MSG_OBBLIGATORI, ex.getMessage());
        verifyNoInteractions(utenteRepository, passwordEncoder);
    }

    @Test
    @DisplayName("TC_1_7: username già presente nel DB -> errore duplicato, nessun salvataggio")
    void registraUsernameGiaPresente() {
        when(utenteRepository.existsByUsername("mario.rossi")).thenReturn(true);

        BusinessException ex = assertThrows(BusinessException.class,
                () -> utenteService.registra(dati("mario.rossi", "mario.rossi@gmail.com", "Password00@")));
        assertEquals(MSG_DUPLICATO, ex.getMessage());
        verify(utenteRepository, never()).saveAndFlush(any());
        verifyNoInteractions(passwordEncoder);
    }

    @Test
    @DisplayName("TC_1_8: email già presente nel DB -> errore duplicato, nessun salvataggio")
    void registraEmailGiaPresente() {
        when(utenteRepository.existsByUsername("mario.rossi")).thenReturn(false);
        when(utenteRepository.existsByEmail("mario.rossi@gmail.com")).thenReturn(true);

        BusinessException ex = assertThrows(BusinessException.class,
                () -> utenteService.registra(dati("mario.rossi", "mario.rossi@gmail.com", "Password00@")));
        assertEquals(MSG_DUPLICATO, ex.getMessage());
        verify(utenteRepository, never()).saveAndFlush(any());
        verifyNoInteractions(passwordEncoder);
    }
}
