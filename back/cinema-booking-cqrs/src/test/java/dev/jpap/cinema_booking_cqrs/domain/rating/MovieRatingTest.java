package dev.jpap.cinema_booking_cqrs.domain.rating;

import dev.jpap.cinema_booking_cqrs.domain.event.MovieRated;
import dev.jpap.cinema_booking_cqrs.domain.exception.InvalidStarRatingException;
import dev.jpap.cinema_booking_cqrs.domain.screening.ScreeningId;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.time.Instant;

import static dev.jpap.cinema_booking_cqrs.domain.DomainFixtures.CUSTOMER_ID;
import static dev.jpap.cinema_booking_cqrs.domain.DomainFixtures.MOVIE_ID;
import static dev.jpap.cinema_booking_cqrs.domain.DomainFixtures.SCREENING_START;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

class MovieRatingTest {

	private static final ScreeningId SCREENING_ID = new ScreeningId(1000);
	private static final ScreeningAttendance ATTENDANCE =
			new ScreeningAttendance(CUSTOMER_ID, MOVIE_ID, SCREENING_ID);

	private final MovieRating movieRating = MovieRating.rateMovie(
			MovieRatingId.generate(), ATTENDANCE, new StarRating(2), SCREENING_START);

	@Test
	void shouldRegisterMovieRatedEvent() {
		assertMovieRatedEvent(2, SCREENING_START);
	}

	@Test
	void shouldReplaceStarsKeepingTheSameIdentityWhenRatedAgain() {
		Instant ratedAgainAt = SCREENING_START.plusSeconds(60);
		movieRating.releaseRegisteredEvents();

		movieRating.replaceStars(ATTENDANCE, new StarRating(5), ratedAgainAt);

		assertThat(movieRating.starRating()).isEqualTo(new StarRating(5));
		assertMovieRatedEvent(5, ratedAgainAt);
	}

	@Test
	void shouldRejectReplacementFromAnotherMovie() {
		ScreeningAttendance otherAttendance = new ScreeningAttendance(CUSTOMER_ID, new MovieId(9), SCREENING_ID);

		assertThatExceptionOfType(IllegalArgumentException.class).isThrownBy(
				() -> movieRating.replaceStars(otherAttendance, new StarRating(5), SCREENING_START));
	}

	@ParameterizedTest
	@ValueSource(ints = {0, 6})
	void shouldRejectStarsOutsideTheAllowedRange(int stars) {
		assertThatExceptionOfType(InvalidStarRatingException.class).isThrownBy(() -> new StarRating(stars));
	}

	private void assertMovieRatedEvent(int stars, Instant occurredAt) {
		assertThat(movieRating.releaseRegisteredEvents()).singleElement()
				.isInstanceOfSatisfying(MovieRated.class, event -> {
					assertThat(event.occurredAt()).isEqualTo(occurredAt);
					assertThat(event.movieRatingId()).isEqualTo(movieRating.id());
					assertThat(event.movieId()).isEqualTo(MOVIE_ID);
					assertThat(event.customerId()).isEqualTo(CUSTOMER_ID);
					assertThat(event.screeningId()).isEqualTo(SCREENING_ID);
					assertThat(event.starRating()).isEqualTo(new StarRating(stars));
				});
	}

}
