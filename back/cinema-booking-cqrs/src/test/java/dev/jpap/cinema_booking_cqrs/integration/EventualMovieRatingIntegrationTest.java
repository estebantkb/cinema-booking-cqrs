package dev.jpap.cinema_booking_cqrs.integration;

import dev.jpap.cinema_booking_cqrs.application.command.RateMovieCommand;
import dev.jpap.cinema_booking_cqrs.application.command.RateMovieCommandHandler;
import dev.jpap.cinema_booking_cqrs.application.query.MovieRatingSummaryView;
import dev.jpap.cinema_booking_cqrs.application.query.MovieRatingsQueryPort;
import dev.jpap.cinema_booking_cqrs.domain.purchase.CustomerId;
import dev.jpap.cinema_booking_cqrs.domain.screening.ScreeningId;
import dev.jpap.cinema_booking_cqrs.infrastructure.synchronization.ondemand.ReadModelRebuilder;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.simple.JdbcClient;

import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

@SpringBootTest(properties = {
		"cinema.synchronization.mode=EVENTUAL",
		"cinema.synchronization.eventual.artificial-delay=700ms"
})
@AutoConfigureMockMvc
class EventualMovieRatingIntegrationTest {

	private static final long MOVIE_ID = 4;
	private static final CustomerId CUSTOMER_ID = new CustomerId(5);
	private static final Duration PROJECTION_TIMEOUT = Duration.ofSeconds(30);

	@Autowired
	private JdbcClient jdbcClient;
	@Autowired
	private ReadModelRebuilder readModelRebuilder;
	@Autowired
	private RateMovieCommandHandler rateMovieCommandHandler;
	@Autowired
	private MovieRatingsQueryPort movieRatingsQueryPort;

	@Test
	void shouldProjectTheRatingAfterTheCommandHasFinished() {
		jdbcClient.sql("delete from movie_rating").update();
		readModelRebuilder.rebuild();

		rateMovieCommandHandler.rateMovie(new RateMovieCommand(findAttendedScreening(), CUSTOMER_ID, 4));

		assertThat(movieRatingsQueryPort.findMovieRating(MOVIE_ID).ratingCount()).isZero();
		await().atMost(PROJECTION_TIMEOUT).untilAsserted(() ->
				assertThat(movieRatingsQueryPort.findMovieRating(MOVIE_ID))
						.isEqualTo(new MovieRatingSummaryView(MOVIE_ID, 4, 1)));
	}

	private ScreeningId findAttendedScreening() {
		return new ScreeningId(jdbcClient.sql("""
				select screening.id
				from screening
				join ticket_purchase on ticket_purchase.screening_id = screening.id
				where screening.movie_id = ? and ticket_purchase.customer_id = ? and screening.starts_at < now()
				limit 1
				""")
				.params(MOVIE_ID, CUSTOMER_ID.value())
				.query(Long.class)
				.single());
	}

}
