export type ScreeningFormat = 'STANDARD' | 'THREE_DIMENSIONAL' | 'IMAX' | 'VIP'

export interface CinemaComplexView {
  cinemaComplexId: number
  name: string
  city: string
  address: string
}

export interface ScreeningShowtimeView {
  screeningId: number
  auditoriumName: string
  screeningFormat: ScreeningFormat
  startsAt: string
  seatPrice: number
  availableSeats: number
  totalSeats: number
}

export interface MovieShowtimesView {
  movieId: number
  title: string
  durationInMinutes: number
  ageRating: string
  screenings: ScreeningShowtimeView[]
}

export interface MovieRatingSummaryView {
  movieId: number
  averageStars: number
  ratingCount: number
}

export interface TopRatedMovieView extends MovieRatingSummaryView {
  title: string
}

export interface ShowtimesView {
  cinemaComplexId: number
  date: string
  movies: MovieShowtimesView[]
}

export interface SeatMapView {
  screeningId: number
  movieTitle: string
  cinemaComplexName: string
  auditoriumName: string
  screeningFormat: ScreeningFormat
  startsAt: string
  seatPrice: number
  rowCount: number
  seatsPerRow: number
  takenSeats: string[]
}

export interface CustomerTicketView {
  ticketPurchaseId: string
  screeningId: number
  status: 'CONFIRMED' | 'CANCELLED'
  movieTitle: string
  cinemaComplexName: string
  auditoriumName: string
  screeningFormat: ScreeningFormat
  startsAt: string
  seatCodes: string[]
  total: number
  purchasedAt: string
}
