package dev.jpap.cinema_booking_cqrs.integration;

import dev.jpap.cinema_booking_cqrs.application.command.RateMovieCommand;
import dev.jpap.cinema_booking_cqrs.application.command.RateMovieCommandHandler;
import dev.jpap.cinema_booking_cqrs.application.query.MovieRatingsQueryPort;
import dev.jpap.cinema_booking_cqrs.application.query.TopRatedMovieView;
import dev.jpap.cinema_booking_cqrs.domain.purchase.CustomerId;
import dev.jpap.cinema_booking_cqrs.domain.screening.ScreeningId;
import dev.jpap.cinema_booking_cqrs.infrastructure.synchronization.ondemand.ReadModelRebuilder;
import dev.jpap.cinema_booking_cqrs.infrastructure.synchronization.scheduled.TopRatedMoviesScheduledJob;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.jdbc.core.simple.JdbcClient;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
class TopRatedMoviesScheduledJobIntegrationTest {

	private static final long MOVIE_ID = 1;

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
	@Autowired
	private TopRatedMoviesScheduledJob topRatedMoviesScheduledJob;

	@BeforeEach
	void rebuildWithoutRatings() {
		jdbcClient.sql("delete from movie_rating").update();
		readModelRebuilder.rebuild();
	}

	@Test
	void shouldCorrectAnAlteredRankingWhenTheJobRuns() {
		rateMovie(1, 5);
		rateMovie(2, 4);
		List<TopRatedMovieView> correctRanking = movieRatingsQueryPort.findTopRatedMovies();

		stringRedisTemplate.opsForZSet().add("cinema:top-rated-movies", Long.toString(MOVIE_ID), 1);
		assertThat(movieRatingsQueryPort.findTopRatedMovies()).isNotEqualTo(correctRanking);
		topRatedMoviesScheduledJob.updateTopRatedMovies();

		assertThat(movieRatingsQueryPort.findTopRatedMovies()).isEqualTo(correctRanking);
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

}