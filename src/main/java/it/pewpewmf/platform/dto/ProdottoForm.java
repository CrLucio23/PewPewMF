package it.pewpewmf.platform.dto;

import it.pewpewmf.platform.model.Attrezzatura;
import it.pewpewmf.platform.model.enums.ZonaCorpo;
import jakarta.validation.constraints.*;
import java.math.BigDecimal;

public record ProdottoForm(
        @NotBlank @Size(max = 255) String nome,
        @NotBlank @Size(max = 255) String codiceSku,
        @Size(max = 10000) String descrizione,
        @NotNull @DecimalMin("0.00") @Digits(integer = 8, fraction = 2) BigDecimal prezzoAcquisto,
        @NotNull @DecimalMin("0.00") @Digits(integer = 8, fraction = 2) BigDecimal prezzoNoleggioSessione,
        @NotNull @Min(0) Integer disponibilitaVendita,
        @NotNull @Min(0) Integer disponibilitaNoleggio,
        @NotNull ZonaCorpo zonaCorpo,
        @Size(max = 255) String categoria,
        @Positive Long partnerId,
        @Size(max = 255) String taglia,
        @Size(max = 255) String materiale,
        @Size(max = 255) String compatibilita) {

    public static ProdottoForm vuoto() {
        return new ProdottoForm("", "", "", BigDecimal.ZERO, BigDecimal.ZERO, 0, 0, null, "", null, "", "", "");
    }

    public static ProdottoForm da(Attrezzatura a) {
        return new ProdottoForm(a.getNome(), a.getCodiceSku(), a.getDescrizione(),
                a.getPrezzoAcquisto(), a.getPrezzoNoleggioSessione(), a.getDisponibilitaVendita(),
                a.getDisponibilitaNoleggio(), a.getZonaCorpo(), a.getCategoria(),
                a.getPartner() == null ? null : a.getPartner().getId(), a.getTaglia(), a.getMateriale(), a.getCompatibilita());
    }
}
