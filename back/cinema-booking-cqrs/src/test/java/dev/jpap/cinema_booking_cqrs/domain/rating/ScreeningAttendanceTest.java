package dev.jpap.cinema_booking_cqrs.domain.rating;

import dev.jpap.cinema_booking_cqrs.domain.exception.ConfirmedPurchaseRequiredException;
import dev.jpap.cinema_booking_cqrs.domain.exception.ScreeningNotStartedException;
import dev.jpap.cinema_booking_cqrs.domain.purchase.CustomerId;
import dev.jpap.cinema_booking_cqrs.domain.purchase.TicketPurchase;
import dev.jpap.cinema_booking_cqrs.domain.purchase.TicketPurchaseId;
import dev.jpap.cinema_booking_cqrs.domain.screening.Screening;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;

import static dev.jpap.cinema_booking_cqrs.domain.DomainFixtures.CURRENT_TIME;
import static dev.jpap.cinema_booking_cqrs.domain.DomainFixtures.CUSTOMER_ID;
import static dev.jpap.cinema_booking_cqrs.domain.DomainFixtures.MOVIE_ID;
import static dev.jpap.cinema_booking_cqrs.domain.DomainFixtures.SCREENING_START;
import static dev.jpap.cinema_booking_cqrs.domain.DomainFixtures.seats;
import static dev.jpap.cinema_booking_cqrs.domain.DomainFixtures.vipScreening;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

class ScreeningAttendanceTest {

	private final Screening screening = vipScreening();
	private final TicketPurchase ticketPurchase = TicketPurchase.purchaseSeats(
			TicketPurchaseId.generate(), CUSTOMER_ID, screening, seats("A1"), CURRENT_TIME);

	@Test
	void shouldAcceptConfirmedPurchaseWhenScreeningHasJustStarted() {
		assertThat(verifyAttendance(CUSTOMER_ID, SCREENING_START))
				.isEqualTo(new ScreeningAttendance(CUSTOMER_ID, MOVIE_ID, screening.id()));
	}

	@Test
	void shouldRejectAttendanceBeforeTheScreeningStarts() {
		assertThatExceptionOfType(ScreeningNotStartedException.class)
				.isThrownBy(() -> verifyAttendance(CUSTOMER_ID, SCREENING_START.minusMillis(1)));
	}

	@Test
	void shouldRejectCustomerWithoutPurchase() {
		assertThatExceptionOfType(ConfirmedPurchaseRequiredException.class)
				.isThrownBy(() -> verifyAttendance(new CustomerId(2), SCREENING_START));
	}

	@Test
	void shouldRejectCancelledPurchase() {
		ticketPurchase.cancel(screening, CURRENT_TIME);

		assertThatExceptionOfType(ConfirmedPurchaseRequiredException.class)
				.isThrownBy(() -> verifyAttendance(CUSTOMER_ID, SCREENING_START));
	}

	private ScreeningAttendance verifyAttendance(CustomerId customerId, Instant currentTime) {
		return ScreeningAttendance.verify(customerId, screening, List.of(ticketPurchase), currentTime);
	}

}
