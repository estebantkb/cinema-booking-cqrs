package dev.jpap.cinema_booking_cqrs.domain.rating;

import dev.jpap.cinema_booking_cqrs.domain.exception.ConfirmedPurchaseRequiredException;
import dev.jpap.cinema_booking_cqrs.domain.exception.ScreeningNotStartedException;
import dev.jpap.cinema_booking_cqrs.domain.purchase.CustomerId;
import dev.jpap.cinema_booking_cqrs.domain.purchase.TicketPurchase;
import dev.jpap.cinema_booking_cqrs.domain.purchase.TicketPurchaseStatus;
import dev.jpap.cinema_booking_cqrs.domain.screening.Screening;
import dev.jpap.cinema_booking_cqrs.domain.screening.ScreeningId;

import java.time.Instant;
import java.util.Collection;

public record ScreeningAttendance(CustomerId customerId, MovieId movieId, ScreeningId screeningId) {

	public static ScreeningAttendance verify(
			CustomerId customerId,
			Screening screening,
			Collection<TicketPurchase> ticketPurchases,
			Instant currentTime) {
		if (ticketPurchases.stream().noneMatch(purchase -> isConfirmed(purchase, customerId, screening.id()))) {
			throw new ConfirmedPurchaseRequiredException(customerId, screening.id());
		}
		if (!screening.hasStarted(currentTime)) {
			throw new ScreeningNotStartedException(screening.id());
		}
		return new ScreeningAttendance(customerId, screening.movieId(), screening.id());
	}

	private static boolean isConfirmed(TicketPurchase purchase, CustomerId customerId, ScreeningId screeningId) {
		return purchase.status() == TicketPurchaseStatus.CONFIRMED
				&& purchase.customerId().equals(customerId)
				&& purchase.screeningId().equals(screeningId);
	}

}
