package dev.jpap.cinema_booking_cqrs.domain.rating;

import java.util.UUID;

public record MovieRatingId(UUID value) {

	public static MovieRatingId generate() {
		return new MovieRatingId(UUID.randomUUID());
	}

}
