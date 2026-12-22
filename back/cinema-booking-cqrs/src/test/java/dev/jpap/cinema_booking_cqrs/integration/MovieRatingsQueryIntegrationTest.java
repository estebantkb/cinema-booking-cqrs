package dev.jpap.cinema_booking_cqrs.integration;

import dev.jpap.cinema_booking_cqrs.application.projection.ProjectionDispatcher;
import dev.jpap.cinema_booking_cqrs.application.projection.SynchronizationMode;
import dev.jpap.cinema_booking_cqrs.application.query.CustomerTicketsQueryPort;
import dev.jpap.cinema_booking_cqrs.application.query.MovieRatingsQueryPort;
import dev.jpap.cinema_booking_cqrs.application.query.TopRatedMovieView;
import dev.jpap.cinema_booking_cqrs.domain.event.MovieRated;
import dev.jpap.cinema_booking_cqrs.domain.purchase.CustomerId;
import dev.jpap.cinema_booking_cqrs.domain.rating.MovieId;
import dev.jpap.cinema_booking_cqrs.domain.rating.MovieRatingId;
import dev.jpap.cinema_booking_cqrs.domain.rating.StarRating;
import dev.jpap.cinema_booking_cqrs.domain.screening.ScreeningId;
import dev.jpap.cinema_booking_cqrs.infrastructure.synchronization.ondemand.ReadModelRebuilder;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.web.servlet.assertj.MockMvcTester;

import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@AutoConfigureMockMvc
class MovieRatingsQueryIntegrationTest {

	@Autowired
	private MockMvcTester mockMvcTester;
	@Autowired
	private JdbcClient jdbcClient;
	@Autowired
	private ReadModelRebuilder readModelRebuilder;
	@Autowired
	private ProjectionDispatcher projectionDispatcher;
	@Autowired
	private MovieRatingsQueryPort movieRatingsQueryPort;
	@Autowired
	private CustomerTicketsQueryPort customerTicketsQueryPort;

	@BeforeEach
	void rebuildWithoutRatings() {
		jdbcClient.sql("delete from movie_rating").update();
		readModelRebuilder.rebuild();
	}

	@Test
	void shouldRespondAverageAndCountOfOneMovie() {
		rateMovie(1, 1, 5);
		rateMovie(1, 2, 4);

		assertThat(mockMvcTester.get().uri("/api/movies/1/rating")).hasStatus(HttpStatus.OK)
				.bodyJson().isLenientlyEqualTo("{\"movieId\":1,\"averageStars\":4.5,\"ratingCount\":2}");
	}

	@Test
	void shouldRespondZeroRatingsForAnUnratedMovie() {
		assertThat(mockMvcTester.get().uri("/api/movies/3/rating")).hasStatus(HttpStatus.OK)
				.bodyJson().isLenientlyEqualTo("{\"movieId\":3,\"averageStars\":0.0,\"ratingCount\":0}");
		assertThat(movieRatingsQueryPort.findTopRatedMovies()).isEmpty();
	}

	@Test
	void shouldOrderTopRatedMoviesByAverage() {
		rateMovie(1, 1, 3);
		rateMovie(2, 1, 5);

		assertThat(mockMvcTester.get().uri("/api/top-rated-movies")).hasStatus(HttpStatus.OK);
		assertThat(movieRatingsQueryPort.findTopRatedMovies()).containsExactly(
				new TopRatedMovieView(2, "La casa de los relojes", 5, 1),
				new TopRatedMovieView(1, "El último faro de Andrómeda", 3, 1));
	}

	@Test
	void shouldIncludeTheScreeningInCustomerTickets() {
		assertThat(customerTicketsQueryPort.findCustomerTickets(1))
				.isNotEmpty()
				.allSatisfy(ticket -> assertThat(ticket.screeningId()).isPositive());
	}

	private void rateMovie(long movieId, long customerId, int stars) {
		projectionDispatcher.dispatch(new MovieRated(
				UUID.randomUUID(), Instant.now(), MovieRatingId.generate(), new MovieId(movieId),
				new CustomerId(customerId), new ScreeningId(1000), new StarRating(stars)), SynchronizationMode.IMMEDIATE);
	}

}
