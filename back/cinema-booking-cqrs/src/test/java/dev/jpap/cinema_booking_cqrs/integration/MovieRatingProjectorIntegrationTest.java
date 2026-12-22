package dev.jpap.cinema_booking_cqrs.integration;

import dev.jpap.cinema_booking_cqrs.application.projection.ProjectionDispatcher;
import dev.jpap.cinema_booking_cqrs.application.projection.SynchronizationMode;
import dev.jpap.cinema_booking_cqrs.domain.event.MovieRated;
import dev.jpap.cinema_booking_cqrs.domain.purchase.CustomerId;
import dev.jpap.cinema_booking_cqrs.domain.rating.MovieId;
import dev.jpap.cinema_booking_cqrs.domain.rating.MovieRatingId;
import dev.jpap.cinema_booking_cqrs.domain.rating.StarRating;
import dev.jpap.cinema_booking_cqrs.domain.screening.ScreeningId;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.redis.core.StringRedisTemplate;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
class MovieRatingProjectorIntegrationTest {

	private static final long MOVIE_ID = 900001;
	private static final String RATINGS_KEY = "cinema:movie-ratings:" + MOVIE_ID;
	private static final String SUMMARY_KEY = "cinema:movie-rating-summary:" + MOVIE_ID;
	private static final String TOP_RATED_MOVIES_KEY = "cinema:top-rated-movies";
	private static final Instant RATED_AT = Instant.parse("2026-12-20T20:00:00Z");

	@Autowired
	private ProjectionDispatcher projectionDispatcher;
	@Autowired
	private StringRedisTemplate stringRedisTemplate;
	@Autowired
	private JsonMapper jsonMapper;

	@BeforeEach
	@AfterEach
	void deleteMovieRatings() {
		stringRedisTemplate.delete(List.of(RATINGS_KEY, SUMMARY_KEY));
		stringRedisTemplate.opsForZSet().remove(TOP_RATED_MOVIES_KEY, Long.toString(MOVIE_ID));
	}

	@Test
	void shouldLeaveTheSameRatingsWhenTheEventIsProjectedTwice() {
		MovieRated rated = movieRated(1, 5, RATED_AT);
		project(rated);
		project(movieRated(2, 4, RATED_AT));
		assertSummary(4.5, 2);

		project(rated);

		assertSummary(4.5, 2);
	}

	@Test
	void shouldReplaceTheRatingOfTheSameCustomer() {
		project(movieRated(1, 2, RATED_AT));
		project(movieRated(1, 5, RATED_AT.plusSeconds(60)));

		assertSummary(5, 1);
	}

	@Test
	void shouldIgnoreAnEventOlderThanTheStoredRating() {
		project(movieRated(1, 5, RATED_AT));
		project(movieRated(1, 1, RATED_AT.minusSeconds(60)));

		assertSummary(5, 1);
	}

	private void project(MovieRated rated) {
		projectionDispatcher.dispatch(rated, SynchronizationMode.IMMEDIATE);
	}

	private void assertSummary(double averageStars, int ratingCount) {
		JsonNode summary = jsonMapper.readTree(stringRedisTemplate.opsForValue().get(SUMMARY_KEY));
		assertThat(summary.get("averageStars").asDouble()).isEqualTo(averageStars);
		assertThat(summary.get("ratingCount").asInt()).isEqualTo(ratingCount);
		assertThat(stringRedisTemplate.opsForHash().size(RATINGS_KEY)).isEqualTo(ratingCount);
		assertThat(stringRedisTemplate.opsForZSet().score(TOP_RATED_MOVIES_KEY, Long.toString(MOVIE_ID)))
				.isEqualTo(averageStars);
	}

	private static MovieRated movieRated(long customerId, int stars, Instant occurredAt) {
		return new MovieRated(UUID.randomUUID(), occurredAt, MovieRatingId.generate(), new MovieId(MOVIE_ID),
				new CustomerId(customerId), new ScreeningId(1000), new StarRating(stars));
	}

}
