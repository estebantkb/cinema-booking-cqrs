package dev.jpap.cinema_booking_cqrs.domain.rating;

import dev.jpap.cinema_booking_cqrs.domain.event.MovieRated;
import dev.jpap.cinema_booking_cqrs.domain.purchase.CustomerId;
import dev.jpap.cinema_booking_cqrs.domain.screening.ScreeningId;
import dev.jpap.cinema_booking_cqrs.domain.shared.AggregateRoot;

import java.time.Instant;
import java.util.UUID;

public class MovieRating extends AggregateRoot {

	private final MovieRatingId id;
	private final CustomerId customerId;
	private final MovieId movieId;
	private ScreeningId screeningId;
	private StarRating starRating;
	private Instant ratedAt;

	private MovieRating(
			MovieRatingId id, ScreeningAttendance attendance, StarRating starRating, Instant ratedAt) {
		this.id = id;
		this.customerId = attendance.customerId();
		this.movieId = attendance.movieId();
		this.screeningId = attendance.screeningId();
		this.starRating = starRating;
		this.ratedAt = ratedAt;
	}

	public static MovieRating rateMovie(
			MovieRatingId id, ScreeningAttendance attendance, StarRating starRating, Instant currentTime) {
		MovieRating movieRating = new MovieRating(id, attendance, starRating, currentTime);
		movieRating.registerMovieRated();
		return movieRating;
	}

	public static MovieRating restore(
			MovieRatingId id, ScreeningAttendance attendance, StarRating starRating, Instant ratedAt) {
		return new MovieRating(id, attendance, starRating, ratedAt);
	}

	public void replaceStars(ScreeningAttendance attendance, StarRating updatedStarRating, Instant currentTime) {
		if (!attendance.customerId().equals(customerId) || !attendance.movieId().equals(movieId)) {
			throw new IllegalArgumentException("Movie rating belongs to a different customer or movie");
		}
		screeningId = attendance.screeningId();
		starRating = updatedStarRating;
		ratedAt = currentTime;
		registerMovieRated();
	}

	private void registerMovieRated() {
		registerEvent(new MovieRated(
				UUID.randomUUID(), ratedAt, id, movieId, customerId, screeningId, starRating));
	}

	public MovieRatingId id() {
		return id;
	}

	public CustomerId customerId() {
		return customerId;
	}

	public MovieId movieId() {
		return movieId;
	}

	public ScreeningId screeningId() {
		return screeningId;
	}

	public StarRating starRating() {
		return starRating;
	}

	public Instant ratedAt() {
		return ratedAt;
	}

}
