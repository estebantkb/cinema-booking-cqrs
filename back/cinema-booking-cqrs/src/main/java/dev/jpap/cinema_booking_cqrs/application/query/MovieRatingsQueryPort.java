package dev.jpap.cinema_booking_cqrs.application.query;

import java.util.List;

public interface MovieRatingsQueryPort {

	MovieRatingSummaryView findMovieRating(long movieId);

	List<TopRatedMovieView> findTopRatedMovies();

}
