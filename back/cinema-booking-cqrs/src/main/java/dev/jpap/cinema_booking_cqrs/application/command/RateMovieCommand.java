package dev.jpap.cinema_booking_cqrs.application.command;

import dev.jpap.cinema_booking_cqrs.domain.purchase.CustomerId;
import dev.jpap.cinema_booking_cqrs.domain.screening.ScreeningId;

public record RateMovieCommand(ScreeningId screeningId, CustomerId customerId, int stars) {
}
