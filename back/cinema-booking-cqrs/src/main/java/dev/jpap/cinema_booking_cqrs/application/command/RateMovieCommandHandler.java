package dev.jpap.cinema_booking_cqrs.application.command;

import dev.jpap.cinema_booking_cqrs.application.correlation.CorrelationContext;
import dev.jpap.cinema_booking_cqrs.domain.exception.NotFoundException;
import dev.jpap.cinema_booking_cqrs.domain.port.DomainEventPublisher;
import dev.jpap.cinema_booking_cqrs.domain.port.MovieRatingRepository;
import dev.jpap.cinema_booking_cqrs.domain.port.ScreeningRepository;
import dev.jpap.cinema_booking_cqrs.domain.port.TicketPurchaseRepository;
import dev.jpap.cinema_booking_cqrs.domain.rating.MovieRating;
import dev.jpap.cinema_booking_cqrs.domain.rating.MovieRatingId;
import dev.jpap.cinema_booking_cqrs.domain.rating.ScreeningAttendance;
import dev.jpap.cinema_booking_cqrs.domain.rating.StarRating;
import dev.jpap.cinema_booking_cqrs.domain.screening.Screening;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;

@Component
public class RateMovieCommandHandler {

	private final TransactionalCommandExecution commandExecution;
	private final ScreeningRepository screeningRepository;
	private final TicketPurchaseRepository ticketPurchaseRepository;
	private final MovieRatingRepository movieRatingRepository;
	private final DomainEventPublisher domainEventPublisher;
	private final Clock clock;

	public RateMovieCommandHandler(
			TransactionalCommandExecution commandExecution,
			ScreeningRepository screeningRepository,
			TicketPurchaseRepository ticketPurchaseRepository,
			MovieRatingRepository movieRatingRepository,
			DomainEventPublisher domainEventPublisher,
			Clock clock) {
		this.commandExecution = commandExecution;
		this.screeningRepository = screeningRepository;
		this.ticketPurchaseRepository = ticketPurchaseRepository;
		this.movieRatingRepository = movieRatingRepository;
		this.domainEventPublisher = domainEventPublisher;
		this.clock = clock;
	}

	public MovieRatingId rateMovie(RateMovieCommand command) {
		String commandParameters = "customer=%d screening=%d stars=%d".formatted(
				command.customerId().value(), command.screeningId().value(), command.stars());
		AtomicReference<MovieRatingId> storedRatingId = new AtomicReference<>();
		commandExecution.execute(
				"RateMovie", commandParameters, () -> storedRatingId.set(rateAndStore(command)));
		return storedRatingId.get();
	}

	private MovieRatingId rateAndStore(RateMovieCommand command) {
		StarRating starRating = new StarRating(command.stars());
		MovieRating movieRating = rateOrReplace(verifyAttendance(command), starRating);
		CorrelationContext.replaceWith(movieRating.id().value().toString());
		movieRatingRepository.save(movieRating);
		domainEventPublisher.publish(movieRating.releaseRegisteredEvents());
		return movieRating.id();
	}

	private ScreeningAttendance verifyAttendance(RateMovieCommand command) {
		Screening screening = screeningRepository.findById(command.screeningId())
				.orElseThrow(() -> new NotFoundException("Screening", command.screeningId().value()));
		return ScreeningAttendance.verify(
				command.customerId(),
				screening,
				ticketPurchaseRepository.findByCustomerAndScreening(command.customerId(), screening.id()),
				clock.instant());
	}

	private MovieRating rateOrReplace(ScreeningAttendance attendance, StarRating starRating) {
		Optional<MovieRating> storedRating =
				movieRatingRepository.findByCustomerAndMovie(attendance.customerId(), attendance.movieId());
		storedRating.ifPresent(movieRating -> movieRating.replaceStars(attendance, starRating, clock.instant()));
		return storedRating.orElseGet(() -> MovieRating.rateMovie(
				MovieRatingId.generate(), attendance, starRating, clock.instant()));
	}

}
