package it.pewpewmf.platform.service;

import it.pewpewmf.platform.model.Utente;
import it.pewpewmf.platform.model.enums.RuoloUtente;
import it.pewpewmf.platform.repository.UtenteRepository;
import java.security.Principal;
import java.time.LocalDateTime;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class UtenteService {
    private final UtenteRepository utenti;
    private final PasswordEncoder passwordEncoder;

    public UtenteService(UtenteRepository utenti, PasswordEncoder passwordEncoder) {
        this.utenti = utenti;
        this.passwordEncoder = passwordEncoder;
    }

    @Transactional
    public Utente registra(Utente dati) {
        if (dati == null || dati.getUsername() == null || dati.getUsername().isBlank()
                || dati.getEmail() == null || dati.getEmail().isBlank()
                || dati.getPassword() == null || dati.getPassword().isBlank()) {
            throw new BusinessException("Username, email e password sono obbligatori");
        }
        String username = dati.getUsername().trim();
        String email = dati.getEmail().trim();
        if (utenti.existsByUsername(username) || utenti.existsByEmail(email)) {
            throw new BusinessException("Username o email già utilizzati");
        }
        Utente utente = new Utente();
        utente.setNome(dati.getNome());
        utente.setCognome(dati.getCognome());
        utente.setUsername(username);
        utente.setEmail(email);
        utente.setPassword(passwordEncoder.encode(dati.getPassword()));
        utente.setRuolo(RuoloUtente.CLIENTE);
        utente.setDataRegistrazione(LocalDateTime.now());
        return utenti.saveAndFlush(utente);
    }

    public Utente getUtenteCorrente() {
        return getUtenteCorrente(SecurityContextHolder.getContext().getAuthentication());
    }

    public Utente getUtenteCorrente(Principal principal) {
        if (principal == null || principal instanceof AnonymousAuthenticationToken
                || (principal instanceof Authentication auth && !auth.isAuthenticated())) {
            throw new BusinessException("Autenticazione richiesta");
        }
        return utenti.findByUsername(principal.getName())
                .filter(u -> !u.isBloccato())
                .orElseThrow(() -> new BusinessException("Utente non trovato"));
    }

    @Transactional
    public void aggiornaProfilo(String nome, String cognome, String email, String telefono) {
        aggiornaAnagrafica(getUtenteCorrente(), nome, cognome, email, telefono);
    }

    private void aggiornaAnagrafica(Utente u, String nome, String cognome, String email, String telefono) {
        if (nome == null || nome.isBlank() || cognome == null || cognome.isBlank()
                || email == null || !email.matches("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$")
                || nome.length() > 100 || cognome.length() > 100 || email.length() > 255
                || telefono != null && !telefono.matches("[+0-9 ()-]{0,30}"))
            throw new BusinessException("Dati anagrafici non validi.");
        utenti.findByEmail(email.trim()).filter(altro -> !altro.getId().equals(u.getId()))
                .ifPresent(altro -> { throw new BusinessException("Email gia utilizzata."); });
        u.setNome(nome.trim()); u.setCognome(cognome.trim());
        u.setEmail(email.trim()); u.setTelefono(telefono);
        utenti.saveAndFlush(u);
    }

    @Transactional
    public void aggiornaIndirizzo(String indirizzo) {
        if (indirizzo == null || indirizzo.isBlank() || indirizzo.length() > 255)
            throw new BusinessException("Inserisci un indirizzo completo, massimo 255 caratteri.");
        getUtenteCorrente().setIndirizzoSpedizione(indirizzo.trim());
    }

    @Transactional
    public void cambiaPassword(String attuale, String nuova) {
        Utente u = getUtenteCorrente();
        if (attuale == null || !passwordEncoder.matches(attuale, u.getPassword()))
            throw new BusinessException("Password attuale errata.");
        if (nuova == null || nuova.length() < 8 || nuova.getBytes(java.nio.charset.StandardCharsets.UTF_8).length > 72)
            throw new BusinessException("La nuova password deve contenere da 8 a 72 caratteri.");
        u.setPassword(passwordEncoder.encode(nuova));
    }

    @Transactional
    public void cancellaProfilo() { getUtenteCorrente().setStatus("bloccato"); }

    public void richiediCancellazione(jakarta.servlet.http.HttpSession session) {
        getUtenteCorrente();
        session.setAttribute("codiceCancellazione", String.valueOf(new java.security.SecureRandom().nextInt(900000) + 100000));
        session.setAttribute("scadenzaCancellazione", java.time.Instant.now().plusSeconds(300));
    }

    @Transactional
    public void confermaCancellazione(String codice, jakarta.servlet.http.HttpSession session) {
        Object atteso = session.getAttribute("codiceCancellazione");
        Object scadenza = session.getAttribute("scadenzaCancellazione");
        session.removeAttribute("codiceCancellazione"); session.removeAttribute("scadenzaCancellazione");
        if (!(scadenza instanceof java.time.Instant istante) || !istante.isAfter(java.time.Instant.now())
                || codice == null || !codice.equals(atteso))
            throw new BusinessException("Codice errato o scaduto. Richiedi un nuovo codice.");
        cancellaProfilo();
    }

    @org.springframework.security.access.prepost.PreAuthorize("hasRole('ADMIN')")
    public java.util.List<Utente> getUtentiAttivi() {
        return utenti.findAll().stream().filter(u -> !u.isBloccato()
                && u.getRuolo() != RuoloUtente.ADMIN && !"admin_generale".equals(u.getUsername())).toList();
    }

    private Utente utenteGestibile(Long id) {
        return utenti.findById(id).filter(u -> !u.isBloccato() && u.getRuolo() != RuoloUtente.ADMIN
                && !"admin_generale".equals(u.getUsername()))
                .orElseThrow(() -> new BusinessException("Utente non gestibile."));
    }

    @Transactional
    @org.springframework.security.access.prepost.PreAuthorize("hasRole('ADMIN')")
    public void modificaUtente(Long id, String nome, String cognome, String email, String telefono) {
        aggiornaAnagrafica(utenteGestibile(id), nome, cognome, email, telefono);
    }

    @Transactional
    @org.springframework.security.access.prepost.PreAuthorize("hasRole('ADMIN')")
    public void cambiaRuolo(Long id, String ruolo) {
        RuoloUtente nuovoRuolo;
        try {
            nuovoRuolo = RuoloUtente.valueOf(ruolo == null ? "" : ruolo);
        } catch (IllegalArgumentException ex) {
            throw new BusinessException("Ruolo non valido.");
        }
        utenteGestibile(id).setRuolo(nuovoRuolo);
    }

    @Transactional
    @org.springframework.security.access.prepost.PreAuthorize("hasRole('ADMIN')")
    public void bloccaUtente(Long id) { utenteGestibile(id).setStatus("bloccato"); }
}
