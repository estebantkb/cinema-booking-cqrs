package dev.jpap.cinema_booking_cqrs.domain.rating;

import dev.jpap.cinema_booking_cqrs.domain.exception.InvalidStarRatingException;

public record StarRating(int stars) {

	private static final int MINIMUM_STARS = 1;
	private static final int MAXIMUM_STARS = 5;

	public StarRating {
		if (stars < MINIMUM_STARS || stars > MAXIMUM_STARS) {
			throw new InvalidStarRatingException(stars);
		}
	}

}
