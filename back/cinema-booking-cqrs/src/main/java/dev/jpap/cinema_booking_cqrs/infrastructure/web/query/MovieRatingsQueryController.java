package dev.jpap.cinema_booking_cqrs.infrastructure.web.query;

import dev.jpap.cinema_booking_cqrs.application.query.MovieRatingSummaryView;
import dev.jpap.cinema_booking_cqrs.application.query.MovieRatingsQueryPort;
import dev.jpap.cinema_booking_cqrs.application.query.TopRatedMovieView;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
class MovieRatingsQueryController {

	private final MovieRatingsQueryPort movieRatingsQueryPort;

	MovieRatingsQueryController(MovieRatingsQueryPort movieRatingsQueryPort) {
		this.movieRatingsQueryPort = movieRatingsQueryPort;
	}

	@GetMapping("/api/movies/{movieId}/rating")
	MovieRatingSummaryView findMovieRating(@PathVariable long movieId) {
		return movieRatingsQueryPort.findMovieRating(movieId);
	}

	@GetMapping("/api/top-rated-movies")
	List<TopRatedMovieView> findTopRatedMovies() {
		return movieRatingsQueryPort.findTopRatedMovies();
	}

}
