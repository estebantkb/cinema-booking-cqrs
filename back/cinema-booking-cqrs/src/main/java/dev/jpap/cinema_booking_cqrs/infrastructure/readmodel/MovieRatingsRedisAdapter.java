package dev.jpap.cinema_booking_cqrs.infrastructure.readmodel;

import dev.jpap.cinema_booking_cqrs.application.query.MovieRatingSummaryView;
import dev.jpap.cinema_booking_cqrs.application.query.MovieRatingsQueryPort;
import dev.jpap.cinema_booking_cqrs.application.query.TopRatedMovieView;
import dev.jpap.cinema_booking_cqrs.infrastructure.logging.QueryExecutionLogger;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ZSetOperations.TypedTuple;
import org.springframework.stereotype.Repository;
import tools.jackson.databind.json.JsonMapper;

import java.util.List;

@Repository
class MovieRatingsRedisAdapter implements MovieRatingsQueryPort {

	private static final int TOP_RATED_MOVIE_LIMIT = 10;

	private final StringRedisTemplate stringRedisTemplate;
	private final JsonMapper jsonMapper;
	private final QueryExecutionLogger queryExecutionLogger;

	MovieRatingsRedisAdapter(
			StringRedisTemplate stringRedisTemplate,
			JsonMapper jsonMapper,
			QueryExecutionLogger queryExecutionLogger) {
		this.stringRedisTemplate = stringRedisTemplate;
		this.jsonMapper = jsonMapper;
		this.queryExecutionLogger = queryExecutionLogger;
	}

	@Override
	public MovieRatingSummaryView findMovieRating(long movieId) {
		return queryExecutionLogger.measure("MovieRating movie=" + movieId, "redis", () -> readSummary(movieId));
	}

	@Override
	public List<TopRatedMovieView> findTopRatedMovies() {
		return queryExecutionLogger.measure("TopRatedMovies", "redis", this::readTopRatedMovies);
	}

	private MovieRatingSummaryView readSummary(long movieId) {
		String summaryJson = stringRedisTemplate.opsForValue().get(ReadModelKeys.movieRatingSummary(movieId));
		return summaryJson == null
				? new MovieRatingSummaryView(movieId, 0, 0)
				: jsonMapper.readValue(summaryJson, MovieRatingSummaryView.class);
	}

	private List<TopRatedMovieView> readTopRatedMovies() {
		return stringRedisTemplate.opsForZSet()
				.reverseRangeWithScores(ReadModelKeys.TOP_RATED_MOVIES, 0, TOP_RATED_MOVIE_LIMIT - 1).stream()
				.map(this::toTopRatedMovie)
				.toList();
	}

	private TopRatedMovieView toTopRatedMovie(TypedTuple<String> rankedMovie) {
		String movieId = rankedMovie.getValue();
		return new TopRatedMovieView(
				Long.parseLong(movieId),
				stringRedisTemplate.<String, String>opsForHash().get(ReadModelKeys.MOVIE_TITLES, movieId),
				rankedMovie.getScore(),
				readSummary(Long.parseLong(movieId)).ratingCount());
	}

}
