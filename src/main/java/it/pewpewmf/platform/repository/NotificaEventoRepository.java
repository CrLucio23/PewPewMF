package it.pewpewmf.platform.repository;

import it.pewpewmf.platform.model.NotificaEvento;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface NotificaEventoRepository extends JpaRepository<NotificaEvento, Long> {
    List<NotificaEvento> findTop20ByInviataFalseOrderByIdAsc();
}
