package dev.jpap.cinema_booking_cqrs.infrastructure.readmodel;

import dev.jpap.cinema_booking_cqrs.application.projection.ReadModelProjector;
import dev.jpap.cinema_booking_cqrs.domain.event.MovieRated;
import dev.jpap.cinema_booking_cqrs.domain.shared.DomainEvent;
import org.springframework.core.io.ClassPathResource;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.RedisScript;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
class MovieRatingProjector implements ReadModelProjector {

	private static final RedisScript<Boolean> STORE_MOVIE_RATING =
			RedisScript.of(new ClassPathResource("redis/store-movie-rating.lua"), Boolean.class);

	private final StringRedisTemplate stringRedisTemplate;

	MovieRatingProjector(StringRedisTemplate stringRedisTemplate) {
		this.stringRedisTemplate = stringRedisTemplate;
	}

	@Override
	public boolean isInterestedIn(DomainEvent event) {
		return event instanceof MovieRated;
	}

	@Override
	public void project(DomainEvent event) {
		if (!(event instanceof MovieRated rated)) {
			throw new IllegalArgumentException("Unsupported event " + event.getClass().getSimpleName());
		}
		long movieId = rated.movieId().value();
		stringRedisTemplate.execute(
				STORE_MOVIE_RATING,
				List.of(
						ReadModelKeys.movieRatings(movieId),
						ReadModelKeys.movieRatingSummary(movieId),
						ReadModelKeys.TOP_RATED_MOVIES),
				Long.toString(movieId),
				Long.toString(rated.customerId().value()),
				Integer.toString(rated.starRating().stars()),
				Long.toString(rated.occurredAt().toEpochMilli()));
	}

}
