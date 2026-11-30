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

    public AdminController(AdminService admin, AttrezzaturaService attrezzature, PartnerEventoService partners) {
        this.admin = admin;
        this.attrezzature = attrezzature;
        this.partners = partners;
    }

    @GetMapping
    public String area(Model model) {
        model.addAttribute("prodotti", attrezzature.getCatalogo());
        model.addAttribute("eventi", partners.getEventi());
        return "admin";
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
        model.addAttribute("partners", partners.getPartners());
        return "admin-evento";
    }

    @PostMapping("/eventi")
    public String creaEvento(@Valid @ModelAttribute("evento") EventoForm evento, BindingResult errori,
                            Model model, RedirectAttributes redirect) {
        if (!errori.hasErrors()) {
            try {
                admin.creaEvento(evento);
                redirect.addFlashAttribute("conferma", "Evento pubblicato nel calendario.");
                return "redirect:/admin";
            } catch (BusinessException ex) {
                errori.reject("evento", ex.getMessage());
            }
        }
        model.addAttribute("partners", partners.getPartners());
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
}
