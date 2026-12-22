package dev.jpap.cinema_booking_cqrs.infrastructure.synchronization.scheduled;

import dev.jpap.cinema_booking_cqrs.infrastructure.readmodel.ReadModelKeys;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.concurrent.TimeUnit;

@Component
public class TopRatedMoviesScheduledJob {

	private static final Logger JOB_LOGGER = LoggerFactory.getLogger("cinema.JOB");

	private static final String AVERAGE_STARS_BY_MOVIE = """
			select movie_id, avg(stars) as average_stars
			from movie_rating
			group by movie_id
			""";

	private final JdbcClient jdbcClient;
	private final StringRedisTemplate stringRedisTemplate;

	TopRatedMoviesScheduledJob(JdbcClient jdbcClient, StringRedisTemplate stringRedisTemplate) {
		this.jdbcClient = jdbcClient;
		this.stringRedisTemplate = stringRedisTemplate;
	}

	@Scheduled(cron = "${cinema.synchronization.top-rated-movies.cron}")
	void updateTopRatedMoviesOnSchedule() {
		try {
			updateTopRatedMovies();
		} catch (DataAccessException exception) {
			JOB_LOGGER.error("TopRatedMovies failed cause={}", exception.getClass().getSimpleName());
		}
	}

	public void updateTopRatedMovies() {
		long startedAtNanoseconds = System.nanoTime();
		List<MovieAverage> movieAverages = jdbcClient.sql(AVERAGE_STARS_BY_MOVIE)
				.query((resultSet, rowNumber) -> new MovieAverage(
						resultSet.getLong("movie_id"), resultSet.getDouble("average_stars")))
				.list();
		stringRedisTemplate.delete(ReadModelKeys.TOP_RATED_MOVIES);
		movieAverages.forEach(movieAverage -> stringRedisTemplate.opsForZSet().add(
				ReadModelKeys.TOP_RATED_MOVIES,
				Long.toString(movieAverage.movieId()),
				movieAverage.averageStars()));
		JOB_LOGGER.info("TopRatedMovies movies={} total={}ms",
				movieAverages.size(),
				TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - startedAtNanoseconds));
	}

	private record MovieAverage(long movieId, double averageStars) {
	}

}