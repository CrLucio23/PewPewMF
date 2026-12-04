package it.pewpewmf.platform.dto;

import jakarta.validation.constraints.*;
import java.time.LocalDateTime;
import java.util.List;
import org.springframework.format.annotation.DateTimeFormat;

public record EventoForm(
        @NotBlank @Size(max = 255) String titolo,
        @Size(max = 10000) String descrizione,
        @NotBlank @Size(max = 255) String luogo,
        @NotNull @Future @DateTimeFormat(pattern = "yyyy-MM-dd'T'HH:mm") LocalDateTime dataInizio,
        @NotNull @DateTimeFormat(pattern = "yyyy-MM-dd'T'HH:mm") LocalDateTime dataFine,
        List<@Positive Long> partnerIds,
        @NotNull @Positive Integer numeroCampo,
        @NotNull @Positive Integer massimoPartecipanti,
        @NotNull @DecimalMin("0.00") @Digits(integer = 8, fraction = 2) java.math.BigDecimal quotaPartecipativa) {
    public static EventoForm vuoto() {
        return new EventoForm("", "", "", null, null, List.of(), null, null, null);
    }

    public static EventoForm da(it.pewpewmf.platform.model.Evento e) {
        return new EventoForm(e.getTitolo(), e.getDescrizione(), e.getLuogo(), e.getDataInizio(),
                e.getDataFine(), e.getPartners().stream().map(it.pewpewmf.platform.model.Partner::getId).toList(),
                e.getNumeroCampo(), e.getMassimoPartecipanti(), e.getQuotaPartecipativa());
    }
}
