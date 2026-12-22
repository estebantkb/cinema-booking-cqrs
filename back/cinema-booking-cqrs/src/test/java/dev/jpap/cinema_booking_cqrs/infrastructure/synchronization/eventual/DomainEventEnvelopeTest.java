package dev.jpap.cinema_booking_cqrs.infrastructure.synchronization.eventual;

import dev.jpap.cinema_booking_cqrs.domain.event.MovieRated;
import dev.jpap.cinema_booking_cqrs.domain.purchase.CustomerId;
import dev.jpap.cinema_booking_cqrs.domain.rating.MovieId;
import dev.jpap.cinema_booking_cqrs.domain.rating.MovieRatingId;
import dev.jpap.cinema_booking_cqrs.domain.rating.StarRating;
import dev.jpap.cinema_booking_cqrs.domain.screening.ScreeningId;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class DomainEventEnvelopeTest {

	private static final MovieRated MOVIE_RATED = new MovieRated(
			UUID.randomUUID(), Instant.parse("2026-12-20T20:00:00Z"), MovieRatingId.generate(),
			new MovieId(2), new CustomerId(1), new ScreeningId(1001), new StarRating(4));

	@Test
	void shouldUseTheMovieAsMessageKeyOfARating() {
		assertThat(DomainEventEnvelope.messageKey(MOVIE_RATED)).isEqualTo("2");
	}

	@Test
	void shouldRestoreTheSameRatingFromJson() {
		JsonMapper jsonMapper = JsonMapper.builder().build();
		String envelopeJson = jsonMapper.writeValueAsString(
				DomainEventEnvelope.wrap(MOVIE_RATED, "correlation", jsonMapper));

		assertThat(jsonMapper.readValue(envelopeJson, DomainEventEnvelope.class).unwrap(jsonMapper))
				.isEqualTo(MOVIE_RATED);
	}

}
