package dev.jpap.cinema_booking_cqrs.infrastructure.readmodel;

import dev.jpap.cinema_booking_cqrs.application.projection.ReadModelProjector;
import dev.jpap.cinema_booking_cqrs.domain.event.MovieRated;
import dev.jpap.cinema_booking_cqrs.domain.shared.DomainEvent;
import org.springframework.stereotype.Component;

@Component
class MovieRatingProjector implements ReadModelProjector {

	private final MovieRatingRedisWriter movieRatingRedisWriter;

	MovieRatingProjector(MovieRatingRedisWriter movieRatingRedisWriter) {
		this.movieRatingRedisWriter = movieRatingRedisWriter;
	}

	@Override
	public boolean isInterestedIn(DomainEvent event) {
		return event instanceof MovieRated;
	}

	@Override
	public void project(DomainEvent event) {
		if (!(event instanceof MovieRated rated)) {
			throw new IllegalArgumentException("Unsupported event " + event.getClass().getSimpleName());
		}
		movieRatingRedisWriter.storeRating(
				rated.movieId().value(),
				rated.customerId().value(),
				rated.starRating().stars(),
				rated.occurredAt());
	}

}
