package dev.jpap.cinema_booking_cqrs.infrastructure.persistence;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import java.time.Instant;
import java.util.HashSet;
import java.util.Set;

@Entity
@Table(name = "screening")
class ScreeningJpaEntity {

	@Id
	private Long id;
	private Long movieId;
	@ManyToOne(optional = false)
	@JoinColumn(name = "auditorium_id")
	private AuditoriumJpaEntity auditorium;
	private Instant startsAt;
	@Version
	private Long version;
	@ElementCollection(fetch = FetchType.EAGER)
	@CollectionTable(name = "screening_sold_seat", joinColumns = @JoinColumn(name = "screening_id"))
	@Column(name = "seat_code", nullable = false)
	private Set<String> soldSeatCodes = new HashSet<>();

	protected ScreeningJpaEntity() {
	}

	void replaceSoldSeatCodes(Set<String> updatedSeatCodes) {
		soldSeatCodes.retainAll(updatedSeatCodes);
		soldSeatCodes.addAll(updatedSeatCodes);
	}

	Long id() {
		return id;
	}

	Long movieId() {
		return movieId;
	}

	AuditoriumJpaEntity auditorium() {
		return auditorium;
	}

	Instant startsAt() {
		return startsAt;
	}

	Set<String> soldSeatCodes() {
		return soldSeatCodes;
	}

}
