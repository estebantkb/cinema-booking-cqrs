package dev.jpap.cinema_booking_cqrs.domain.screening;

import dev.jpap.cinema_booking_cqrs.domain.catalog.ScreeningFormat;
import dev.jpap.cinema_booking_cqrs.domain.catalog.SeatLayout;
import dev.jpap.cinema_booking_cqrs.domain.exception.InvalidSeatQuantityException;
import dev.jpap.cinema_booking_cqrs.domain.exception.ScreeningAlreadyStartedException;
import dev.jpap.cinema_booking_cqrs.domain.exception.SeatAlreadyTakenException;
import dev.jpap.cinema_booking_cqrs.domain.exception.SeatNotInAuditoriumException;
import dev.jpap.cinema_booking_cqrs.domain.rating.MovieId;
import dev.jpap.cinema_booking_cqrs.domain.shared.Money;

import java.time.Instant;
import java.util.Collection;
import java.util.Collections;
import java.util.Set;
import java.util.SortedSet;
import java.util.TreeSet;
import java.util.function.Predicate;
import java.util.stream.Collectors;

public class Screening {

	private static final int MINIMUM_SEATS_PER_PURCHASE = 1;
	private static final int MAXIMUM_SEATS_PER_PURCHASE = 10;

	private final ScreeningId id;
	private final MovieId movieId;
	private final ScreeningFormat screeningFormat;
	private final SeatLayout seatLayout;
	private final Instant startsAt;
	private final SortedSet<SeatCode> takenSeats;

	public Screening(
			ScreeningId id,
			MovieId movieId,
			ScreeningFormat screeningFormat,
			SeatLayout seatLayout,
			Instant startsAt,
			Collection<SeatCode> takenSeats) {
		this.id = id;
		this.movieId = movieId;
		this.screeningFormat = screeningFormat;
		this.seatLayout = seatLayout;
		this.startsAt = startsAt;
		this.takenSeats = new TreeSet<>(takenSeats);
	}

	public Money sellSeats(Set<SeatCode> requestedSeats, Instant currentTime) {
		verifySeatQuantity(requestedSeats);
		verifyNotStarted(currentTime);
		verifySeatsExistInAuditorium(requestedSeats);
		verifySeatsAreFree(requestedSeats);
		takenSeats.addAll(requestedSeats);
		return seatPrice().multipliedBy(requestedSeats.size());
	}

	public void releaseSeats(Set<SeatCode> releasedSeats) {
		takenSeats.removeAll(releasedSeats);
	}

	public boolean hasStarted(Instant currentTime) {
		return !currentTime.isBefore(startsAt);
	}

	private void verifySeatQuantity(Set<SeatCode> requestedSeats) {
		int seatQuantity = requestedSeats.size();
		if (seatQuantity < MINIMUM_SEATS_PER_PURCHASE || seatQuantity > MAXIMUM_SEATS_PER_PURCHASE) {
			throw new InvalidSeatQuantityException(seatQuantity);
		}
	}

	private void verifyNotStarted(Instant currentTime) {
		if (hasStarted(currentTime)) {
			throw new ScreeningAlreadyStartedException(id);
		}
	}

	private void verifySeatsExistInAuditorium(Set<SeatCode> requestedSeats) {
		SortedSet<SeatCode> missingSeats = selectSeats(requestedSeats, seat -> !seatLayout.contains(seat));
		if (!missingSeats.isEmpty()) {
			throw new SeatNotInAuditoriumException(missingSeats);
		}
	}

	private void verifySeatsAreFree(Set<SeatCode> requestedSeats) {
		SortedSet<SeatCode> alreadyTakenSeats = selectSeats(requestedSeats, takenSeats::contains);
		if (!alreadyTakenSeats.isEmpty()) {
			throw new SeatAlreadyTakenException(alreadyTakenSeats);
		}
	}

	private static SortedSet<SeatCode> selectSeats(Set<SeatCode> seats, Predicate<SeatCode> condition) {
		return seats.stream().filter(condition).collect(Collectors.toCollection(TreeSet::new));
	}

	public ScreeningId id() {
		return id;
	}

	public MovieId movieId() {
		return movieId;
	}

	public Instant startsAt() {
		return startsAt;
	}

	public Money seatPrice() {
		return screeningFormat.basePrice();
	}

	public SortedSet<SeatCode> takenSeats() {
		return Collections.unmodifiableSortedSet(takenSeats);
	}

}
