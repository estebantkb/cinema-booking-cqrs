package dev.jpap.cinema_booking_cqrs.integration;

import dev.jpap.cinema_booking_cqrs.application.command.RateMovieCommand;
import dev.jpap.cinema_booking_cqrs.application.command.RateMovieCommandHandler;
import dev.jpap.cinema_booking_cqrs.application.query.MovieRatingsQueryPort;
import dev.jpap.cinema_booking_cqrs.domain.purchase.CustomerId;
import dev.jpap.cinema_booking_cqrs.domain.screening.ScreeningId;
import dev.jpap.cinema_booking_cqrs.infrastructure.synchronization.ondemand.ReadModelRebuilder;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.jdbc.core.simple.JdbcClient;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
class MovieRatingsRebuildIntegrationTest {

	private static final long MOVIE_ID = 1;
	private static final List<String> RATING_KEYS = List.of(
			"cinema:movie-ratings:1", "cinema:movie-rating-summary:1", "cinema:top-rated-movies");

	@Autowired
	private JdbcClient jdbcClient;
	@Autowired
	private StringRedisTemplate stringRedisTemplate;
	@Autowired
	private ReadModelRebuilder readModelRebuilder;
	@Autowired
	private RateMovieCommandHandler rateMovieCommandHandler;
	@Autowired
	private MovieRatingsQueryPort movieRatingsQueryPort;

	@BeforeEach
	void rebuildWithoutRatings() {
		jdbcClient.sql("delete from movie_rating").update();
		readModelRebuilder.rebuild();
	}

	@Test
	void shouldRestoreTheSameRatingsWhenReadModelsAreRebuilt() {
		rateMovie(1, 5);
		rateMovie(2, 4);
		List<Object> projectedViews = readViews();

		stringRedisTemplate.delete(RATING_KEYS);
		assertThat(readViews()).isNotEqualTo(projectedViews);
		readModelRebuilder.rebuild();

		assertThat(readViews()).isEqualTo(projectedViews);
	}

	private void rateMovie(long customerId, int stars) {
		long attendedScreeningId = jdbcClient.sql("""
				select screening.id
				from screening
				join ticket_purchase on ticket_purchase.screening_id = screening.id
				where screening.movie_id = ? and ticket_purchase.customer_id = ? and screening.starts_at < now()
				limit 1
				""")
				.params(MOVIE_ID, customerId)
				.query(Long.class)
				.single();
		rateMovieCommandHandler.rateMovie(
				new RateMovieCommand(new ScreeningId(attendedScreeningId), new CustomerId(customerId), stars));
	}

	private List<Object> readViews() {
		Map<Object, Object> ratings = stringRedisTemplate.opsForHash().entries("cinema:movie-ratings:1");
		return List.of(
				ratings, movieRatingsQueryPort.findMovieRating(MOVIE_ID), movieRatingsQueryPort.findTopRatedMovies());
	}

}
