package dev.jpap.cinema_booking_cqrs.infrastructure.readmodel;

import dev.jpap.cinema_booking_cqrs.application.projection.ReadModelProjector;
import dev.jpap.cinema_booking_cqrs.application.query.CustomerTicketView;
import dev.jpap.cinema_booking_cqrs.domain.event.TicketPurchaseCancelled;
import dev.jpap.cinema_booking_cqrs.domain.event.TicketsPurchased;
import dev.jpap.cinema_booking_cqrs.domain.purchase.CustomerId;
import dev.jpap.cinema_booking_cqrs.domain.purchase.TicketPurchaseStatus;
import dev.jpap.cinema_booking_cqrs.domain.screening.SeatCode;
import dev.jpap.cinema_booking_cqrs.domain.shared.DomainEvent;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

@Component
class CustomerTicketsProjector implements ReadModelProjector {

	private final StringRedisTemplate stringRedisTemplate;
	private final JsonMapper jsonMapper;

	CustomerTicketsProjector(StringRedisTemplate stringRedisTemplate, JsonMapper jsonMapper) {
		this.stringRedisTemplate = stringRedisTemplate;
		this.jsonMapper = jsonMapper;
	}

	@Override
	public boolean isInterestedIn(DomainEvent event) {
		return event instanceof TicketsPurchased || event instanceof TicketPurchaseCancelled;
	}

	@Override
	public void project(DomainEvent event) {
		switch (event) {
			case TicketsPurchased purchased -> addTicket(purchased);
			case TicketPurchaseCancelled cancelled -> markAsCancelled(cancelled);
			default -> throw new IllegalArgumentException("Unsupported event " + event.getClass().getSimpleName());
		}
	}

	private void addTicket(TicketsPurchased purchased) {
		long screeningId = purchased.screeningId().value();
		String layoutJson = stringRedisTemplate.opsForValue().get(ReadModelKeys.seatMapLayout(screeningId));
		if (layoutJson == null) {
			throw new IllegalStateException("Read model has no seat map layout for screening " + screeningId);
		}
		SeatMapLayout layout = jsonMapper.readValue(layoutJson, SeatMapLayout.class);
		storeTicket(purchased.customerId(), new CustomerTicketView(
				purchased.ticketPurchaseId().value(),
				screeningId,
				TicketPurchaseStatus.CONFIRMED.name(),
				layout.movieTitle(),
				layout.cinemaComplexName(),
				layout.auditoriumName(),
				layout.screeningFormat(),
				layout.startsAt(),
				purchased.seats().stream().map(SeatCode::toString).toList(),
				purchased.total().amount(),
				purchased.occurredAt()));
	}

	private void markAsCancelled(TicketPurchaseCancelled cancelled) {
		String ticketPurchaseId = cancelled.ticketPurchaseId().value().toString();
		String ticketJson = stringRedisTemplate.<String, String>opsForHash()
				.get(ReadModelKeys.customerTickets(cancelled.customerId().value()), ticketPurchaseId);
		if (ticketJson == null) {
			throw new IllegalStateException("Read model has no ticket purchase " + ticketPurchaseId);
		}
		CustomerTicketView ticket = jsonMapper.readValue(ticketJson, CustomerTicketView.class);
		storeTicket(cancelled.customerId(), new CustomerTicketView(
				ticket.ticketPurchaseId(),
				ticket.screeningId(),
				TicketPurchaseStatus.CANCELLED.name(),
				ticket.movieTitle(),
				ticket.cinemaComplexName(),
				ticket.auditoriumName(),
				ticket.screeningFormat(),
				ticket.startsAt(),
				ticket.seatCodes(),
				ticket.total(),
				ticket.purchasedAt()));
	}

	private void storeTicket(CustomerId customerId, CustomerTicketView ticket) {
		stringRedisTemplate.opsForHash().put(
				ReadModelKeys.customerTickets(customerId.value()),
				ticket.ticketPurchaseId().toString(),
				jsonMapper.writeValueAsString(ticket));
	}

}
