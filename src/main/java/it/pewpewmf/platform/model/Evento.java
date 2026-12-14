package it.pewpewmf.platform.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.JoinTable;
import jakarta.persistence.ManyToMany;
import jakarta.validation.constraints.NotNull;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Entity
public class Evento {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @NotNull
    @Column(nullable = false)
    private String titolo;

    @Column(columnDefinition = "TEXT")
    private String descrizione;

    @NotNull
    @Column(nullable = false)
    private String luogo;

    @NotNull
    @Column(nullable = false)
    private LocalDateTime dataInizio;

    @NotNull
    @Column(nullable = false)
    private LocalDateTime dataFine;

    private String immagineUrl;

    @jakarta.persistence.ManyToMany
    private List<Utente> organizzatori = new ArrayList<>();
    private Integer numeroCampo;
    private Integer massimoPartecipanti;
    private java.math.BigDecimal quotaPartecipativa;
    public List<Utente> getOrganizzatori() { return organizzatori; }
    public Integer getNumeroCampo() { return numeroCampo; }
    public void setNumeroCampo(Integer valore) { numeroCampo = valore; }
    public Integer getMassimoPartecipanti() { return massimoPartecipanti; }
    public void setMassimoPartecipanti(Integer valore) { massimoPartecipanti = valore; }
    public java.math.BigDecimal getQuotaPartecipativa() { return quotaPartecipativa; }
    public void setQuotaPartecipativa(java.math.BigDecimal valore) { quotaPartecipativa = valore; }

    @ManyToMany
    @JoinTable(name = "evento_partner",
            joinColumns = @JoinColumn(name = "evento_id"),
            inverseJoinColumns = @JoinColumn(name = "partner_id"))
    private List<Partner> partners = new ArrayList<>();

    public Evento() {
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getTitolo() {
        return titolo;
    }

    public void setTitolo(String titolo) {
        this.titolo = titolo;
    }

    public String getDescrizione() {
        return descrizione;
    }

    public void setDescrizione(String descrizione) {
        this.descrizione = descrizione;
    }

    public String getLuogo() {
        return luogo;
    }

    public void setLuogo(String luogo) {
        this.luogo = luogo;
    }

    public LocalDateTime getDataInizio() {
        return dataInizio;
    }

    public void setDataInizio(LocalDateTime dataInizio) {
        this.dataInizio = dataInizio;
    }

    public LocalDateTime getDataFine() {
        return dataFine;
    }

    public void setDataFine(LocalDateTime dataFine) {
        this.dataFine = dataFine;
    }

    public String getImmagineUrl() {
        return immagineUrl;
    }

    public void setImmagineUrl(String immagineUrl) {
        this.immagineUrl = immagineUrl;
    }

    public List<Partner> getPartners() {
        return partners;
    }

    public void setPartners(List<Partner> partners) {
        this.partners = partners;
    }
}
