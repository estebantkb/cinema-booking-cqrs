package dev.jpap.cinema_booking_cqrs.infrastructure.persistence;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "movie_rating")
class MovieRatingJpaEntity {

	@Id
	private UUID id;
	private Long customerId;
	private Long movieId;
	private Long screeningId;
	private int stars;
	private Instant ratedAt;
	@Version
	private Long version;

	protected MovieRatingJpaEntity() {
	}

	MovieRatingJpaEntity(UUID id, Long customerId, Long movieId, Long screeningId, int stars, Instant ratedAt) {
		this.id = id;
		this.customerId = customerId;
		this.movieId = movieId;
		this.screeningId = screeningId;
		this.stars = stars;
		this.ratedAt = ratedAt;
	}

	void replaceStars(Long updatedScreeningId, int updatedStars, Instant updatedRatedAt) {
		this.screeningId = updatedScreeningId;
		this.stars = updatedStars;
		this.ratedAt = updatedRatedAt;
	}

	UUID id() {
		return id;
	}

	Long customerId() {
		return customerId;
	}

	Long movieId() {
		return movieId;
	}

	Long screeningId() {
		return screeningId;
	}

	int stars() {
		return stars;
	}

	Instant ratedAt() {
		return ratedAt;
	}

}
