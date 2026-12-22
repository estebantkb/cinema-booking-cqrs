package dev.jpap.cinema_booking_cqrs.infrastructure.synchronization.ondemand;

import dev.jpap.cinema_booking_cqrs.infrastructure.readmodel.MovieRatingRedisWriter;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.List;

@Component
class MovieRatingsRebuilder {

	private static final String ALL_MOVIE_RATINGS = """
			select movie_id, customer_id, stars, rated_at
			from movie_rating
			""";

	private final JdbcClient jdbcClient;
	private final MovieRatingRedisWriter movieRatingRedisWriter;

	MovieRatingsRebuilder(JdbcClient jdbcClient, MovieRatingRedisWriter movieRatingRedisWriter) {
		this.jdbcClient = jdbcClient;
		this.movieRatingRedisWriter = movieRatingRedisWriter;
	}

	void rebuild() {
		List<MovieRatingRow> movieRatings =
				jdbcClient.sql(ALL_MOVIE_RATINGS).query(MovieRatingsRebuilder::readMovieRating).list();
		movieRatings.forEach(movieRating -> movieRatingRedisWriter.storeRating(
				movieRating.movieId(), movieRating.customerId(), movieRating.stars(), movieRating.ratedAt()));
	}

	private static MovieRatingRow readMovieRating(ResultSet resultSet, int rowNumber) throws SQLException {
		return new MovieRatingRow(
				resultSet.getLong("movie_id"),
				resultSet.getLong("customer_id"),
				resultSet.getInt("stars"),
				resultSet.getObject("rated_at", OffsetDateTime.class).toInstant());
	}

	private record MovieRatingRow(long movieId, long customerId, int stars, Instant ratedAt) {
	}

}
