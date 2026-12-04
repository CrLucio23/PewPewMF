package it.pewpewmf.platform.model;

import jakarta.persistence.*;

@Entity
public class NotificaEvento {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private String destinatario;
    @Column(columnDefinition = "TEXT")
    private String testo;
    private boolean inviata;
    public Long getId() { return id; }
    public String getDestinatario() { return destinatario; }
    public void setDestinatario(String valore) { destinatario = valore; }
    public String getTesto() { return testo; }
    public void setTesto(String valore) { testo = valore; }
    public boolean isInviata() { return inviata; }
    public void setInviata(boolean valore) { inviata = valore; }
}
