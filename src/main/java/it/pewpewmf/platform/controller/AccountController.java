package it.pewpewmf.platform.controller;

import it.pewpewmf.platform.service.BusinessException;
import it.pewpewmf.platform.service.OrdineService;
import it.pewpewmf.platform.service.PrenotazioneService;
import it.pewpewmf.platform.service.TicketSupportoService;
import it.pewpewmf.platform.service.UtenteService;
import org.springframework.stereotype.Controller;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
public class AccountController {
    private final UtenteService utenti;
    private final OrdineService ordini;
    private final PrenotazioneService prenotazioni;
    private final TicketSupportoService tickets;

    public AccountController(UtenteService utenti, OrdineService ordini,
                             PrenotazioneService prenotazioni, TicketSupportoService tickets) {
        this.utenti = utenti;
        this.ordini = ordini;
        this.prenotazioni = prenotazioni;
        this.tickets = tickets;
    }

    @GetMapping("/account")
    public String account(Model model) {
        model.addAttribute("utente", utenti.getUtenteCorrente());
        model.addAttribute("ordini", ordini.getStoricoUtente());
        model.addAttribute("prenotazioni", prenotazioni.getStoricoUtente());
        model.addAttribute("tickets", tickets.getTicketsUtente());
        return "account";
    }

    @PostMapping("/account/profilo")
    public String profilo(@RequestParam String nome, @RequestParam String cognome,
                          @RequestParam String email, @RequestParam String telefono, RedirectAttributes redirect) {
        utenti.aggiornaProfilo(nome, cognome, email, telefono);
        redirect.addFlashAttribute("conferma", "Profilo aggiornato.");
        return "redirect:/account#profilo";
    }

    @PostMapping("/account/indirizzo")
    public String indirizzo(@RequestParam String indirizzo, RedirectAttributes redirect) {
        utenti.aggiornaIndirizzo(indirizzo);
        redirect.addFlashAttribute("conferma", "Indirizzo aggiornato.");
        return "redirect:/account#indirizzi";
    }

    @PostMapping("/account/password")
    public String password(@RequestParam String attuale, @RequestParam String nuova, RedirectAttributes redirect) {
        utenti.cambiaPassword(attuale, nuova);
        redirect.addFlashAttribute("conferma", "Password aggiornata.");
        return "redirect:/account#profilo";
    }

    @PostMapping("/account/cancellazione/codice")
    public String codice(HttpSession session) {
        utenti.richiediCancellazione(session);
        return "redirect:/account#profilo";
    }

    @PostMapping("/account/cancellazione")
    public String cancella(@RequestParam String codice, HttpServletRequest request, HttpServletResponse response) {
        utenti.confermaCancellazione(codice, request.getSession());
        new org.springframework.security.web.authentication.logout.SecurityContextLogoutHandler().logout(request, response,
                org.springframework.security.core.context.SecurityContextHolder.getContext().getAuthentication());
        return "redirect:/";
    }

    @org.springframework.web.bind.annotation.ExceptionHandler({BusinessException.class, org.springframework.dao.DataIntegrityViolationException.class})
    public String errore(Exception ex, RedirectAttributes redirect) {
        redirect.addFlashAttribute("errore", ex instanceof BusinessException ? ex.getMessage() : "Email gia utilizzata.");
        return "redirect:/account#profilo";
    }

    @PostMapping("/account/prenotazioni/{id}/annulla")
    public String annulla(@PathVariable Long id, RedirectAttributes redirect) {
        try {
            prenotazioni.annullaPrenotazione(id);
            redirect.addFlashAttribute("conferma", "Prenotazione annullata");
        } catch (BusinessException ex) {
            redirect.addFlashAttribute("errore", ex.getMessage());
        }
        return "redirect:/account#prenotazioni";
    }
}
