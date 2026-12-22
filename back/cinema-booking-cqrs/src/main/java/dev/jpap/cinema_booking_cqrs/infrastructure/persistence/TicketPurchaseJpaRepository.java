package dev.jpap.cinema_booking_cqrs.infrastructure.persistence;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

interface TicketPurchaseJpaRepository extends JpaRepository<TicketPurchaseJpaEntity, UUID> {

	List<TicketPurchaseJpaEntity> findByCustomerIdAndScreeningId(Long customerId, Long screeningId);

}
