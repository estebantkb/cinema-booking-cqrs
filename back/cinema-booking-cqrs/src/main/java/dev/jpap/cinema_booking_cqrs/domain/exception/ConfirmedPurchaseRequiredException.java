package dev.jpap.cinema_booking_cqrs.domain.exception;

import dev.jpap.cinema_booking_cqrs.domain.purchase.CustomerId;
import dev.jpap.cinema_booking_cqrs.domain.screening.ScreeningId;

public class ConfirmedPurchaseRequiredException extends BusinessRuleViolationException {

	public ConfirmedPurchaseRequiredException(CustomerId customerId, ScreeningId screeningId) {
		super("Customer %d has no confirmed purchase for screening %d"
				.formatted(customerId.value(), screeningId.value()));
	}

}
