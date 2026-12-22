package dev.jpap.cinema_booking_cqrs.infrastructure.persistence;

import dev.jpap.cinema_booking_cqrs.domain.port.TicketPurchaseRepository;
import dev.jpap.cinema_booking_cqrs.domain.purchase.CustomerId;
import dev.jpap.cinema_booking_cqrs.domain.purchase.TicketPurchase;
import dev.jpap.cinema_booking_cqrs.domain.purchase.TicketPurchaseId;
import dev.jpap.cinema_booking_cqrs.domain.screening.ScreeningId;
import dev.jpap.cinema_booking_cqrs.domain.screening.SeatCode;
import dev.jpap.cinema_booking_cqrs.domain.shared.Money;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

@Repository
class TicketPurchasePersistenceAdapter implements TicketPurchaseRepository {

	private final TicketPurchaseJpaRepository ticketPurchaseJpaRepository;

	TicketPurchasePersistenceAdapter(TicketPurchaseJpaRepository ticketPurchaseJpaRepository) {
		this.ticketPurchaseJpaRepository = ticketPurchaseJpaRepository;
	}

	@Override
	public Optional<TicketPurchase> findById(TicketPurchaseId ticketPurchaseId) {
		return ticketPurchaseJpaRepository.findById(ticketPurchaseId.value())
				.map(TicketPurchasePersistenceAdapter::toDomain);
	}

	@Override
	public List<TicketPurchase> findByCustomerAndScreening(CustomerId customerId, ScreeningId screeningId) {
		return ticketPurchaseJpaRepository
				.findByCustomerIdAndScreeningId(customerId.value(), screeningId.value()).stream()
				.map(TicketPurchasePersistenceAdapter::toDomain)
				.toList();
	}

	@Override
	public void save(TicketPurchase ticketPurchase) {
		ticketPurchaseJpaRepository.findById(ticketPurchase.id().value()).ifPresentOrElse(
				storedTicketPurchase -> storedTicketPurchase.changeStatus(ticketPurchase.status()),
				() -> ticketPurchaseJpaRepository.save(toNewEntity(ticketPurchase)));
	}

	private static TicketPurchase toDomain(TicketPurchaseJpaEntity ticketPurchase) {
		return TicketPurchase.restore(
				new TicketPurchaseId(ticketPurchase.id()),
				new CustomerId(ticketPurchase.customerId()),
				new ScreeningId(ticketPurchase.screeningId()),
				ticketPurchase.seatCodes().stream().map(SeatCode::parse).toList(),
				Money.usd(ticketPurchase.total()),
				ticketPurchase.purchasedAt(),
				ticketPurchase.status());
	}

	private static TicketPurchaseJpaEntity toNewEntity(TicketPurchase ticketPurchase) {
		return new TicketPurchaseJpaEntity(
				ticketPurchase.id().value(),
				ticketPurchase.customerId().value(),
				ticketPurchase.screeningId().value(),
				ticketPurchase.total().amount(),
				ticketPurchase.status(),
				ticketPurchase.purchasedAt(),
				ticketPurchase.seats().stream().map(SeatCode::toString).collect(Collectors.toSet()));
	}

}
