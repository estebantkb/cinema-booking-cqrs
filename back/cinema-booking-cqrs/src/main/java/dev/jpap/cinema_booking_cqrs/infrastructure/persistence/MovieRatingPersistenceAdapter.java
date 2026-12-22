package dev.jpap.cinema_booking_cqrs.infrastructure.persistence;

import dev.jpap.cinema_booking_cqrs.domain.port.MovieRatingRepository;
import dev.jpap.cinema_booking_cqrs.domain.purchase.CustomerId;
import dev.jpap.cinema_booking_cqrs.domain.rating.MovieId;
import dev.jpap.cinema_booking_cqrs.domain.rating.MovieRating;
import dev.jpap.cinema_booking_cqrs.domain.rating.MovieRatingId;
import dev.jpap.cinema_booking_cqrs.domain.rating.ScreeningAttendance;
import dev.jpap.cinema_booking_cqrs.domain.rating.StarRating;
import dev.jpap.cinema_booking_cqrs.domain.screening.ScreeningId;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
class MovieRatingPersistenceAdapter implements MovieRatingRepository {

	private final MovieRatingJpaRepository movieRatingJpaRepository;

	MovieRatingPersistenceAdapter(MovieRatingJpaRepository movieRatingJpaRepository) {
		this.movieRatingJpaRepository = movieRatingJpaRepository;
	}

	@Override
	public Optional<MovieRating> findByCustomerAndMovie(CustomerId customerId, MovieId movieId) {
		return movieRatingJpaRepository.findByCustomerIdAndMovieId(customerId.value(), movieId.value())
				.map(MovieRatingPersistenceAdapter::toDomain);
	}

	@Override
	public void save(MovieRating movieRating) {
		movieRatingJpaRepository.findById(movieRating.id().value()).ifPresentOrElse(
				storedRating -> storedRating.replaceStars(
						movieRating.screeningId().value(), movieRating.starRating().stars(), movieRating.ratedAt()),
				() -> movieRatingJpaRepository.save(toNewEntity(movieRating)));
		try {
			movieRatingJpaRepository.flush();
		} catch (DataIntegrityViolationException exception) {
			throw new OptimisticLockingFailureException("Movie was rated concurrently by the same customer", exception);
		}
	}

	private static MovieRating toDomain(MovieRatingJpaEntity movieRating) {
		return MovieRating.restore(
				new MovieRatingId(movieRating.id()),
				new ScreeningAttendance(
						new CustomerId(movieRating.customerId()),
						new MovieId(movieRating.movieId()),
						new ScreeningId(movieRating.screeningId())),
				new StarRating(movieRating.stars()),
				movieRating.ratedAt());
	}

	private static MovieRatingJpaEntity toNewEntity(MovieRating movieRating) {
		return new MovieRatingJpaEntity(
				movieRating.id().value(),
				movieRating.customerId().value(),
				movieRating.movieId().value(),
				movieRating.screeningId().value(),
				movieRating.starRating().stars(),
				movieRating.ratedAt());
	}

}
