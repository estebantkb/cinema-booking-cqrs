package dev.jpap.cinema_booking_cqrs.domain;

import dev.jpap.cinema_booking_cqrs.domain.catalog.ScreeningFormat;
import dev.jpap.cinema_booking_cqrs.domain.catalog.SeatLayout;
import dev.jpap.cinema_booking_cqrs.domain.purchase.CustomerId;
import dev.jpap.cinema_booking_cqrs.domain.rating.MovieId;
import dev.jpap.cinema_booking_cqrs.domain.screening.Screening;
import dev.jpap.cinema_booking_cqrs.domain.screening.ScreeningId;
import dev.jpap.cinema_booking_cqrs.domain.screening.SeatCode;

import java.time.Duration;
import java.time.Instant;
import java.util.Arrays;
import java.util.Set;
import java.util.stream.Collectors;

public final class DomainFixtures {

	public static final Instant CURRENT_TIME = Instant.parse("2030-05-10T15:00:00Z");
	public static final Instant SCREENING_START = CURRENT_TIME.plus(Duration.ofHours(5));
	public static final CustomerId CUSTOMER_ID = new CustomerId(1);
	public static final MovieId MOVIE_ID = new MovieId(2);

	private DomainFixtures() {
	}

	public static Screening vipScreening() {
		return new Screening(
				new ScreeningId(1000),
				MOVIE_ID,
				ScreeningFormat.VIP,
				new SeatLayout(4, 8),
				SCREENING_START,
				Set.of());
	}

	public static Set<SeatCode> seats(String... seatCodes) {
		return Arrays.stream(seatCodes).map(SeatCode::parse).collect(Collectors.toSet());
	}

}
