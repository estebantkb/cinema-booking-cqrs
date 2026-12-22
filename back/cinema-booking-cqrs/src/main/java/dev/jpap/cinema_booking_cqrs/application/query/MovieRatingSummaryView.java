package dev.jpap.cinema_booking_cqrs.application.query;

public record MovieRatingSummaryView(long movieId, double averageStars, int ratingCount) {
}
