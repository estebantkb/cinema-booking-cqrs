package dev.jpap.cinema_booking_cqrs.domain.exception;

public class InvalidStarRatingException extends BusinessRuleViolationException {

	public InvalidStarRatingException(int stars) {
		super("A rating must have between 1 and 5 stars, received " + stars);
	}

}
