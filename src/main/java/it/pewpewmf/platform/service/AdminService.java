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
@PreAuthorize("hasRole('ADMIN')")
@Transactional
public class AdminService {
    private final AttrezzaturaRepository attrezzature;
    private final PartnerRepository partners;
    private final EventoRepository eventi;
    private final FotoProdottoService foto;

    public AdminService(AttrezzaturaRepository attrezzature, PartnerRepository partners,
                        EventoRepository eventi, FotoProdottoService foto) {
        this.attrezzature = attrezzature;
        this.partners = partners;
        this.eventi = eventi;
        this.foto = foto;
    }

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
        articolo.setZonaCorpo(form.zonaCorpo());
        articolo.setPrezzoAcquisto(form.prezzoAcquisto());
        articolo.setPrezzoNoleggioSessione(form.prezzoNoleggioSessione());
        articolo.setDisponibilitaVendita(form.disponibilitaVendita());
        articolo.setDisponibilitaNoleggio(form.disponibilitaNoleggio());
        articolo.setPartner(partner);
        attrezzature.saveAndFlush(articolo);
    }

    public void creaEvento(@Valid EventoForm form) {
        if (!form.dataFine().isAfter(form.dataInizio())) {
            throw new BusinessException("La fine dell'evento deve essere successiva all'inizio.");
        }
        List<Long> ids = form.partnerIds() == null ? List.of() : form.partnerIds().stream().distinct().toList();
        List<Partner> selezionati = partners.findAllById(ids);
        if (selezionati.size() != ids.size()) throw new BusinessException("Partner non trovato.");
        Evento evento = new Evento();
        evento.setTitolo(form.titolo().trim());
        evento.setDescrizione(form.descrizione());
        evento.setLuogo(form.luogo().trim());
        evento.setDataInizio(form.dataInizio());
        evento.setDataFine(form.dataFine());
        evento.setPartners(selezionati);
        eventi.saveAndFlush(evento);
    }
}
