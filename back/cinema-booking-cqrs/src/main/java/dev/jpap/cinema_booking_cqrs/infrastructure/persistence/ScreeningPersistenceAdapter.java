package dev.jpap.cinema_booking_cqrs.infrastructure.persistence;

import dev.jpap.cinema_booking_cqrs.domain.catalog.SeatLayout;
import dev.jpap.cinema_booking_cqrs.domain.exception.SeatAlreadyTakenException;
import dev.jpap.cinema_booking_cqrs.domain.port.ScreeningRepository;
import dev.jpap.cinema_booking_cqrs.domain.rating.MovieId;
import dev.jpap.cinema_booking_cqrs.domain.screening.Screening;
import dev.jpap.cinema_booking_cqrs.domain.screening.ScreeningId;
import dev.jpap.cinema_booking_cqrs.domain.screening.SeatCode;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.Set;
import java.util.SortedSet;
import java.util.TreeSet;
import java.util.stream.Collectors;

@Repository
class ScreeningPersistenceAdapter implements ScreeningRepository {

	private final ScreeningJpaRepository screeningJpaRepository;

	ScreeningPersistenceAdapter(ScreeningJpaRepository screeningJpaRepository) {
		this.screeningJpaRepository = screeningJpaRepository;
	}

	@Override
	public Optional<Screening> findById(ScreeningId screeningId) {
		return screeningJpaRepository.findById(screeningId.value()).map(ScreeningPersistenceAdapter::toDomain);
	}

	@Override
	public void save(Screening screening) {
		ScreeningJpaEntity storedScreening = screeningJpaRepository.findById(screening.id().value()).orElseThrow();
		SortedSet<SeatCode> newlySoldSeats = new TreeSet<>(screening.takenSeats());
		storedScreening.soldSeatCodes().forEach(seatCode -> newlySoldSeats.remove(SeatCode.parse(seatCode)));
		storedScreening.replaceSoldSeatCodes(screening.takenSeats().stream()
				.map(SeatCode::toString)
				.collect(Collectors.toSet()));
		try {
			screeningJpaRepository.flush();
		} catch (OptimisticLockingFailureException | DataIntegrityViolationException exception) {
			if (newlySoldSeats.isEmpty()) {
				throw exception;
			}
			throw new SeatAlreadyTakenException(newlySoldSeats);
		}
	}

	private static Screening toDomain(ScreeningJpaEntity screening) {
		AuditoriumJpaEntity auditorium = screening.auditorium();
		Set<SeatCode> takenSeats = screening.soldSeatCodes().stream()
				.map(SeatCode::parse)
				.collect(Collectors.toSet());
		return new Screening(
				new ScreeningId(screening.id()),
				new MovieId(screening.movieId()),
				auditorium.screeningFormat(),
				new SeatLayout(auditorium.rowCount(), auditorium.seatsPerRow()),
				screening.startsAt(),
				takenSeats);
	}

}
