package it.pewpewmf.platform.controller;

import it.pewpewmf.platform.dto.EventoForm;
import it.pewpewmf.platform.dto.ProdottoForm;
import it.pewpewmf.platform.model.enums.ZonaCorpo;
import it.pewpewmf.platform.service.*;
import jakarta.validation.Valid;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/admin")
public class AdminController {
    private final AdminService admin;
    private final AttrezzaturaService attrezzature;
    private final PartnerEventoService partners;
    private final UtenteService utenti;

    public AdminController(AdminService admin, AttrezzaturaService attrezzature, PartnerEventoService partners, UtenteService utenti) {
        this.admin = admin;
        this.attrezzature = attrezzature;
        this.partners = partners;
        this.utenti = utenti;
    }

    @GetMapping
    public String area(Model model) {
        model.addAttribute("utente", utenti.getUtenteCorrente());
        model.addAllAttributes(admin.getPannelli());
        return "admin";
    }

    @PostMapping("/prodotti/{id}/elimina")
    public String elimina(@PathVariable Long id, RedirectAttributes redirect) {
        admin.eliminaProdotto(id);
        redirect.addFlashAttribute("conferma", "Prodotto rimosso dal catalogo.");
        return "redirect:/admin#catalogo";
    }

    @PostMapping("/ordini/{id}/stato")
    public String stato(@PathVariable Long id, @RequestParam String stato, RedirectAttributes redirect) {
        admin.statoOrdine(id, stato);
        redirect.addFlashAttribute("conferma", "Stato ordine aggiornato.");
        return "redirect:/admin#ordini";
    }

    @PostMapping("/partners")
    public String partner(@RequestParam String nome, @RequestParam String descrizione,
                          @RequestParam String fornitura, @RequestParam String sede, RedirectAttributes redirect) {
        admin.aggiungiPartner(nome, descrizione, fornitura, sede);
        redirect.addFlashAttribute("conferma", "Partner aggiunto.");
        return "redirect:/admin#partners";
    }

    @PostMapping("/utenti/{id}")
    public String utente(@PathVariable Long id, @RequestParam String nome, @RequestParam String cognome,
                         @RequestParam String email, @RequestParam String telefono, RedirectAttributes redirect) {
        utenti.modificaUtente(id, nome, cognome, email, telefono);
        redirect.addFlashAttribute("conferma", "Utente aggiornato.");
        return "redirect:/admin#utenti";
    }

    @PostMapping("/utenti/{id}/blocca")
    public String blocca(@PathVariable Long id, RedirectAttributes redirect) {
        utenti.bloccaUtente(id);
        redirect.addFlashAttribute("conferma", "Utente bloccato.");
        return "redirect:/admin#utenti";
    }

    @PostMapping("/utenti/{id}/ruolo")
    public String ruolo(@PathVariable Long id, @RequestParam String ruolo, RedirectAttributes redirect) {
        utenti.cambiaRuolo(id, ruolo);
        redirect.addFlashAttribute("conferma", "Ruolo utente aggiornato.");
        return "redirect:/admin#utenti";
    }

    @GetMapping("/eventi/{id}/modifica")
    public String modificaEvento(@PathVariable Long id, Model model) {
        model.addAttribute("evento", EventoForm.da(admin.getEvento(id)));
        model.addAttribute("eventoId", id);
        model.addAttribute("numeroOrganizzatori", admin.getEvento(id).getOrganizzatori().size());
        model.addAttribute("partners", partners.getPartners());
        return "admin-evento";
    }

    @PostMapping("/eventi/{id}/partecipa")
    public String partecipa(@PathVariable Long id, RedirectAttributes redirect) {
        admin.partecipaEvento(id);
        redirect.addFlashAttribute("conferma", "Partecipazione come organizzatore confermata.");
        return "redirect:/admin#calendario";
    }

    @GetMapping("/prodotti/nuovo")
    public String nuovoProdotto(Model model) {
        model.addAttribute("prodotto", ProdottoForm.vuoto());
        return preparaProdotto(null, model);
    }

    @GetMapping("/prodotti/{id}/modifica")
    public String modificaProdotto(@PathVariable Long id, Model model) {
        model.addAttribute("prodotto", ProdottoForm.da(attrezzature.getAttrezzatura(id)));
        return preparaProdotto(id, model);
    }

    @PostMapping({"/prodotti", "/prodotti/{id}"})
    public String salvaProdotto(@PathVariable(required = false) Long id,
                               @Valid @ModelAttribute("prodotto") ProdottoForm prodotto,
                               BindingResult errori, @RequestParam(required = false) MultipartFile foto,
                               Model model, RedirectAttributes redirect) {
        if (errori.hasErrors()) return preparaProdotto(id, model);
        try {
            admin.salvaProdotto(id, prodotto, foto);
        } catch (BusinessException ex) {
            errori.reject("prodotto", ex.getMessage());
            return preparaProdotto(id, model);
        } catch (DataIntegrityViolationException ex) {
            errori.reject("prodotto", "Salvataggio non riuscito: verifica che il codice SKU sia univoco.");
            return preparaProdotto(id, model);
        }
        redirect.addFlashAttribute("conferma", "Prodotto salvato nel catalogo.");
        return "redirect:/admin";
    }

    private String preparaProdotto(Long id, Model model) {
        model.addAttribute("prodottoId", id);
        model.addAttribute("fotoAttuale", id == null ? null : attrezzature.getAttrezzatura(id).getImmagineUrl());
        model.addAttribute("zone", ZonaCorpo.values());
        model.addAttribute("partners", partners.getPartners());
        return "admin-prodotto";
    }

    @GetMapping("/eventi/nuovo")
    public String nuovoEvento(Model model) {
        model.addAttribute("evento", EventoForm.vuoto());
        model.addAttribute("numeroOrganizzatori", 1);
        model.addAttribute("partners", partners.getPartners());
        return "admin-evento";
    }

    @PostMapping({"/eventi", "/eventi/{id}"})
    public String creaEvento(@PathVariable(required = false) Long id, @Valid @ModelAttribute("evento") EventoForm evento, BindingResult errori,
                            Model model, RedirectAttributes redirect) {
        if (!errori.hasErrors()) {
            try {
                admin.salvaEvento(id, evento);
                redirect.addFlashAttribute("conferma", "Evento pubblicato nel calendario.");
                return "redirect:/admin#eventi";
            } catch (BusinessException ex) {
                errori.reject("evento", ex.getMessage());
            }
        }
        model.addAttribute("partners", partners.getPartners());
        model.addAttribute("eventoId", id);
        model.addAttribute("numeroOrganizzatori", id == null ? 1 : admin.getEvento(id).getOrganizzatori().size());
        return "admin-evento";
    }

    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public String fotoTroppoGrande(RedirectAttributes redirect) {
        redirect.addFlashAttribute("errore", "Foto troppo grande: il limite e di 5 MB. Riapri il prodotto e riprova.");
        return "redirect:/admin";
    }

    @ExceptionHandler(BusinessException.class)
    public String prodottoNonTrovato(BusinessException ex, RedirectAttributes redirect) {
        redirect.addFlashAttribute("errore", ex.getMessage());
        return "redirect:/admin";
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    public String datiDuplicati(RedirectAttributes redirect) {
        redirect.addFlashAttribute("errore", "Dati non salvati: verifica i valori univoci, come l'email.");
        return "redirect:/admin";
    }
}
