package dev.jpap.cinema_booking_cqrs.infrastructure.readmodel;

import org.springframework.core.io.ClassPathResource;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.RedisScript;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.List;

@Component
public class MovieRatingRedisWriter {

	private static final RedisScript<Boolean> STORE_MOVIE_RATING =
			RedisScript.of(new ClassPathResource("redis/store-movie-rating.lua"), Boolean.class);

	private final StringRedisTemplate stringRedisTemplate;

	MovieRatingRedisWriter(StringRedisTemplate stringRedisTemplate) {
		this.stringRedisTemplate = stringRedisTemplate;
	}

	public void storeRating(long movieId, long customerId, int stars, Instant ratedAt) {
		stringRedisTemplate.execute(
				STORE_MOVIE_RATING,
				List.of(
						ReadModelKeys.movieRatings(movieId),
						ReadModelKeys.movieRatingSummary(movieId),
						ReadModelKeys.TOP_RATED_MOVIES),
				Long.toString(movieId),
				Long.toString(customerId),
				Integer.toString(stars),
				Long.toString(ratedAt.toEpochMilli()));
	}

}
