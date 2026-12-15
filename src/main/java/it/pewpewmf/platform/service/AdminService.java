package it.pewpewmf.platform.service;

import it.pewpewmf.platform.dto.EventoForm;
import it.pewpewmf.platform.dto.ProdottoForm;
import it.pewpewmf.platform.model.Attrezzatura;
import it.pewpewmf.platform.model.Evento;
import it.pewpewmf.platform.model.Partner;
import it.pewpewmf.platform.repository.AttrezzaturaRepository;
import it.pewpewmf.platform.repository.EventoRepository;
import it.pewpewmf.platform.repository.PartnerRepository;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.multipart.MultipartFile;

@Service
@Validated
@PreAuthorize("hasAnyRole('ADMIN','SUPPORTO','ORGANIZZATORE')")
@Transactional
public class AdminService {
    private final AttrezzaturaRepository attrezzature;
    private final PartnerRepository partners;
    private final EventoRepository eventi;
    private final FotoProdottoService foto;
    private final UtenteService utenti;
    private final it.pewpewmf.platform.repository.SessioneGiocoRepository sessioni;
    private final it.pewpewmf.platform.repository.PrenotazioneRepository prenotazioni;
    private final it.pewpewmf.platform.repository.OrdineRepository ordini;
    private final NotificaEventoService notifiche;
    private final jakarta.persistence.EntityManager em;

    public AdminService(AttrezzaturaRepository attrezzature, PartnerRepository partners,
                        EventoRepository eventi, FotoProdottoService foto, UtenteService utenti,
                        it.pewpewmf.platform.repository.SessioneGiocoRepository sessioni,
                        it.pewpewmf.platform.repository.PrenotazioneRepository prenotazioni,
                        it.pewpewmf.platform.repository.OrdineRepository ordini,
                        NotificaEventoService notifiche, jakarta.persistence.EntityManager em) {
        this.attrezzature = attrezzature;
        this.partners = partners;
        this.eventi = eventi;
        this.foto = foto;
        this.utenti = utenti; this.sessioni = sessioni; this.prenotazioni = prenotazioni;
        this.ordini = ordini; this.notifiche = notifiche; this.em = em;
    }

    @PreAuthorize("hasAnyRole('ADMIN','SUPPORTO')")
    public void salvaProdotto(Long id, @Valid ProdottoForm form, MultipartFile immagine) {
        Attrezzatura articolo = id == null ? new Attrezzatura() : attrezzature.findById(id)
                .orElseThrow(() -> new BusinessException("Prodotto non trovato."));
        String sku = form.codiceSku().trim();
        if (attrezzature.existsByCodiceSkuAndIdNot(sku, id == null ? -1L : id)) {
            throw new BusinessException("Il codice SKU appartiene gia a un altro prodotto.");
        }
        Partner partner = form.partnerId() == null ? null : partners.findById(form.partnerId())
                .orElseThrow(() -> new BusinessException("Partner non trovato."));
        if (id == null || immagine != null && !immagine.isEmpty()) {
            articolo.setImmagineUrl(foto.salva(immagine));
        }
        articolo.setNome(form.nome().trim());
        articolo.setCodiceSku(sku);
        articolo.setDescrizione(form.descrizione());
        articolo.setCategoria(form.categoria());
        articolo.setTaglia(form.taglia());
        articolo.setMateriale(form.materiale());
        articolo.setCompatibilita(form.compatibilita());
        articolo.setZonaCorpo(form.zonaCorpo());
        articolo.setPrezzoAcquisto(form.prezzoAcquisto());
        articolo.setPrezzoNoleggioSessione(form.prezzoNoleggioSessione());
        articolo.setDisponibilitaVendita(form.disponibilitaVendita());
        articolo.setDisponibilitaNoleggio(form.disponibilitaNoleggio());
        articolo.setPartner(partner);
        attrezzature.saveAndFlush(articolo);
    }

    @PreAuthorize("hasAnyRole('ADMIN','ORGANIZZATORE')")
    public void creaEvento(@Valid EventoForm form) { salvaEvento(null, form); }

    @PreAuthorize("hasAnyRole('ADMIN','ORGANIZZATORE')")
    public void salvaEvento(Long id, @Valid EventoForm form) {
        if (!form.dataFine().isAfter(form.dataInizio())) {
            throw new BusinessException("La fine dell'evento deve essere successiva all'inizio.");
        }
        List<Long> ids = form.partnerIds() == null ? List.of() : form.partnerIds().stream().distinct().toList();
        List<Partner> selezionati = partners.findAllById(ids);
        if (selezionati.size() != ids.size()) throw new BusinessException("Partner non trovato.");
        Evento evento = id == null ? new Evento() : getEvento(id);
        String prima = descrivi(evento);
        if (id == null) evento.getOrganizzatori().add(utenti.getUtenteCorrente());
        evento.setTitolo(form.titolo().trim());
        evento.setDescrizione(form.descrizione());
        evento.setLuogo(form.luogo().trim());
        evento.setDataInizio(form.dataInizio());
        evento.setDataFine(form.dataFine());
        evento.setPartners(selezionati);
        evento.setNumeroCampo(form.numeroCampo());
        evento.setMassimoPartecipanti(form.massimoPartecipanti());
        evento.setQuotaPartecipativa(form.quotaPartecipativa());
        eventi.saveAndFlush(evento);
        var associate = sessioni.findAll().stream().filter(s -> s.getEventoAssociato() != null
                && evento.getId().equals(s.getEventoAssociato().getId())).toList();
        if (associate.isEmpty() && id == null) {
            var s = new it.pewpewmf.platform.model.SessioneGioco();
            s.setEventoAssociato(evento); s.setPostiDisponibili(form.massimoPartecipanti());
            sincronizzaSessione(s, form); sessioni.save(s);
        } else {
            for (var s : associate) {
                em.lock(s, jakarta.persistence.LockModeType.PESSIMISTIC_WRITE); em.refresh(s);
                int occupati = s.getPostiTotali() - s.getPostiDisponibili();
                if (form.massimoPartecipanti() < occupati) throw new BusinessException("Capienza inferiore ai partecipanti iscritti.");
                s.setPostiDisponibili(form.massimoPartecipanti() - occupati);
                sincronizzaSessione(s, form);
            }
        }
        if (id != null && !prima.equals(descrivi(evento))) {
            String testo = "Evento aggiornato.\nPrima:\n" + prima + "\nOra:\n" + descrivi(evento);
            var destinatari = new java.util.HashSet<String>();
            evento.getOrganizzatori().forEach(u -> destinatari.add(u.getEmail()));
            prenotazioni.findAll().stream().filter(p -> p.getSessioneGioco().getEventoAssociato() != null
                    && evento.getId().equals(p.getSessioneGioco().getEventoAssociato().getId())
                    && p.getStato() == it.pewpewmf.platform.model.enums.StatoPrenotazione.CONFERMATA)
                    .forEach(p -> destinatari.add(p.getUtente().getEmail()));
            destinatari.forEach(email -> notifiche.accoda(email, testo));
        }
    }

    private String descrivi(Evento e) {
        return e.getTitolo() + "\n" + e.getDescrizione() + "\nLuogo: " + e.getLuogo()
                + "\nInizio: " + e.getDataInizio() + "\nFine: " + e.getDataFine()
                + "\nCampo: " + e.getNumeroCampo() + "\nPosti: " + e.getMassimoPartecipanti()
                + "\nQuota: " + e.getQuotaPartecipativa() + "\nPartner: "
                + e.getPartners().stream().map(Partner::getNome).sorted().toList();
    }

    private void sincronizzaSessione(it.pewpewmf.platform.model.SessioneGioco s, EventoForm f) {
        s.setTitolo(f.titolo()); s.setDescrizione(f.descrizione());
        s.setCampo("Campo " + f.numeroCampo()); s.setDataOraInizio(f.dataInizio());
        s.setDurataOre((int) Math.max(1, (java.time.Duration.between(f.dataInizio(), f.dataFine()).toMinutes() + 59) / 60));
        s.setPrezzoBaseSessione(f.quotaPartecipativa()); s.setPostiTotali(f.massimoPartecipanti());
    }

    public Evento getEvento(Long id) {
        return eventi.findById(id).orElseThrow(() -> new BusinessException("Evento non trovato."));
    }

    public java.util.Map<String, Object> getPannelli() {
        var ruolo = utenti.getUtenteCorrente().getRuolo();
        var dati = new java.util.HashMap<String, Object>();
        if (ruolo == it.pewpewmf.platform.model.enums.RuoloUtente.ADMIN
                || ruolo == it.pewpewmf.platform.model.enums.RuoloUtente.SUPPORTO) {
            dati.put("prodotti", attrezzature.findAll().stream().filter(a -> !a.isArchiviato()).toList());
            dati.put("ordini", ordini.findAll().stream().sorted(java.util.Comparator.comparing(it.pewpewmf.platform.model.Ordine::getDataOrdine).reversed()).toList());
        }
        if (ruolo == it.pewpewmf.platform.model.enums.RuoloUtente.ADMIN
                || ruolo == it.pewpewmf.platform.model.enums.RuoloUtente.ORGANIZZATORE) {
            dati.put("eventi", eventi.findAll());
            dati.put("calendario", calendario());
        }
        if (ruolo == it.pewpewmf.platform.model.enums.RuoloUtente.ADMIN) {
            dati.put("utenti", utenti.getUtentiAttivi());
            dati.put("ruoli", it.pewpewmf.platform.model.enums.RuoloUtente.values());
        }
        return dati;
    }

    @PreAuthorize("hasAnyRole('ADMIN','ORGANIZZATORE')")
    public void partecipaEvento(Long id) {
        var e = em.find(Evento.class, id, jakarta.persistence.LockModeType.PESSIMISTIC_WRITE);
        if (e == null) throw new BusinessException("Evento non trovato.");
        var u = utenti.getUtenteCorrente();
        if (!e.getDataFine().isAfter(java.time.LocalDateTime.now())) throw new BusinessException("Evento concluso.");
        if (e.getOrganizzatori().stream().noneMatch(o -> o.getId().equals(u.getId()))) e.getOrganizzatori().add(u);
    }

    @PreAuthorize("hasAnyRole('ADMIN','ORGANIZZATORE')")
    public List<Evento> calendario() {
        Long id = utenti.getUtenteCorrente().getId();
        return eventi.findAll().stream().filter(e -> e.getOrganizzatori().stream().anyMatch(u -> id.equals(u.getId())))
                .sorted(java.util.Comparator.comparing(Evento::getDataInizio)).toList();
    }

    @PreAuthorize("hasAnyRole('ADMIN','SUPPORTO')")
    public void eliminaProdotto(Long id) {
        var a = attrezzature.findById(id).orElseThrow(() -> new BusinessException("Prodotto non trovato."));
        // I riferimenti storici degli acquisti e dei noleggi devono restare consultabili.
        a.setArchiviato(true);
    }

    @PreAuthorize("hasAnyRole('ADMIN','SUPPORTO')")
    public List<it.pewpewmf.platform.model.Ordine> getOrdini() { return ordini.findAll(); }

    @PreAuthorize("hasAnyRole('ADMIN','SUPPORTO')")
    public void statoOrdine(Long id, String stato) {
        if (!List.of("IN_PREPARAZIONE", "SPEDITO", "CONSEGNATO").contains(stato))
            throw new BusinessException("Stato ordine non valido.");
        ordini.findById(id).orElseThrow(() -> new BusinessException("Ordine non trovato.")).setStatoOrdine(stato);
    }

    @PreAuthorize("hasRole('ADMIN')")
    public void aggiungiPartner(String nome, String descrizione, String fornitura, String sede) {
        if (nome == null || nome.isBlank() || nome.length() > 255 || sede == null || sede.isBlank()
                || sede.length() > 255 || fornitura == null || fornitura.isBlank() || fornitura.length() > 255
                || descrizione == null || descrizione.isBlank() || descrizione.length() > 10000)
            throw new BusinessException("Compila tutti i dati del partner.");
        Partner p = new Partner(); p.setNome(nome.trim()); p.setDescrizione(descrizione);
        p.setCategoriaPartner(fornitura); p.setSedeLegale(sede); partners.save(p);
    }
}
