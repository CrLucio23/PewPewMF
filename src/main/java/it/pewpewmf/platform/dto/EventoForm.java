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
        List<@Positive Long> partnerIds) {
    public static EventoForm vuoto() {
        return new EventoForm("", "", "", null, null, List.of());
    }
}
