package com.akira.parqueos.ticket.repository;

import com.akira.parqueos.ticket.domain.TicketTarifaSnapshot;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TicketTarifaSnapshotRepository extends JpaRepository<TicketTarifaSnapshot, Long> {
}
