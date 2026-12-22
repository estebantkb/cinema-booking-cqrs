package dev.jpap.cinema_booking_cqrs.domain.port;

import dev.jpap.cinema_booking_cqrs.domain.purchase.CustomerId;
import dev.jpap.cinema_booking_cqrs.domain.purchase.TicketPurchase;
import dev.jpap.cinema_booking_cqrs.domain.purchase.TicketPurchaseId;
import dev.jpap.cinema_booking_cqrs.domain.screening.ScreeningId;

import java.util.List;
import java.util.Optional;

public interface TicketPurchaseRepository {

	Optional<TicketPurchase> findById(TicketPurchaseId ticketPurchaseId);

	List<TicketPurchase> findByCustomerAndScreening(CustomerId customerId, ScreeningId screeningId);

	void save(TicketPurchase ticketPurchase);

}
