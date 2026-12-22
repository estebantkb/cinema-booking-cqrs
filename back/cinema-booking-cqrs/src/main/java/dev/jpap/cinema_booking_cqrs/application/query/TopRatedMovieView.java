package dev.jpap.cinema_booking_cqrs.application.query;

public record TopRatedMovieView(long movieId, String title, double averageStars, int ratingCount) {
}
