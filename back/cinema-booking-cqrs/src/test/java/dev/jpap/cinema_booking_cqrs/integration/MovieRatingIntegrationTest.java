package dev.jpap.cinema_booking_cqrs.integration;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

import java.time.Duration;
import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@AutoConfigureMockMvc
class MovieRatingIntegrationTest {

	private static final long MOVIE_ID = 1;
	private static final long CUSTOMER_ID = 2;
	private static final long VIP_AUDITORIUM_ID = 6;

	@Autowired
	private MockMvcTester mockMvcTester;
	@Autowired
	private JdbcClient jdbcClient;

	private long attendedScreeningId;

	@BeforeEach
	void findAttendedScreening() {
		jdbcClient.sql("delete from movie_rating").update();
		attendedScreeningId = jdbcClient.sql("""
				select screening.id
				from screening
				join ticket_purchase on ticket_purchase.screening_id = screening.id
				where screening.movie_id = :movieId
				  and ticket_purchase.customer_id = :customerId
				  and screening.starts_at < now()
				limit 1
				""")
				.param("movieId", MOVIE_ID)
				.param("customerId", CUSTOMER_ID)
				.query(Long.class)
				.single();
	}

	@Test
	void shouldKeepOneRatingPerCustomerAndMovieWhenRatedAgain() {
		assertThat(postRating(attendedScreeningId, 2)).hasStatus(HttpStatus.CREATED)
				.bodyJson().extractingPath("$.movieRatingId").isNotNull();
		assertThat(postRating(attendedScreeningId, 5)).hasStatus(HttpStatus.CREATED);

		assertThat(findStoredStars()).containsExactly(5);
	}

	@Test
	void shouldRespondUnprocessableContentWithViolatedRule() {
		long upcomingScreeningId = TestScreenings.insertScreening(
				jdbcClient, MOVIE_ID, VIP_AUDITORIUM_ID, Instant.now().plus(Duration.ofDays(70))).value();

		assertThat(postRating(upcomingScreeningId, 4)).hasStatus(HttpStatus.UNPROCESSABLE_CONTENT)
				.bodyJson().extractingPath("$.rule").isEqualTo("ConfirmedPurchaseRequired");
		assertThat(postRating(attendedScreeningId, 6)).hasStatus(HttpStatus.UNPROCESSABLE_CONTENT)
				.bodyJson().extractingPath("$.rule").isEqualTo("InvalidStarRating");
		assertThat(findStoredStars()).isEmpty();
	}

	@Test
	void shouldRespondNotFoundForUnknownScreening() {
		assertThat(postRating(1, 4)).hasStatus(HttpStatus.NOT_FOUND);
	}

	private MvcTestResult postRating(long screeningId, int stars) {
		return mockMvcTester.post().uri("/api/movie-ratings")
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"screeningId\":%d,\"customerId\":%d,\"stars\":%d}"
						.formatted(screeningId, CUSTOMER_ID, stars))
				.exchange();
	}

	private List<Integer> findStoredStars() {
		return jdbcClient.sql("select stars from movie_rating where customer_id = ? and movie_id = ?")
				.params(CUSTOMER_ID, MOVIE_ID)
				.query(Integer.class)
				.list();
	}

}
