import Alert from '@mui/material/Alert'
import Paper from '@mui/material/Paper'
import Stack from '@mui/material/Stack'
import Table from '@mui/material/Table'
import TableBody from '@mui/material/TableBody'
import TableCell from '@mui/material/TableCell'
import TableContainer from '@mui/material/TableContainer'
import TableHead from '@mui/material/TableHead'
import TableRow from '@mui/material/TableRow'
import Typography from '@mui/material/Typography'
import { fetchTopRatedMovies } from '../api/cinemaApi.ts'
import { useRemoteView } from '../api/useRemoteView.ts'
import type { TopRatedMovieView } from '../api/views.ts'
import AverageStars from '../components/AverageStars.tsx'
import LoadingIndicator from '../components/LoadingIndicator.tsx'

function TopRatedMoviesTable({ topRatedMovies }: { topRatedMovies: TopRatedMovieView[] }) {
  if (topRatedMovies.length === 0) {
    return <Alert severity="info">Todavía no hay películas calificadas.</Alert>
  }
  return (
    <TableContainer component={Paper}>
      <Table aria-label="Ranking de películas">
        <TableHead>
          <TableRow>
            <TableCell>Puesto</TableCell>
            <TableCell>Película</TableCell>
            <TableCell>Promedio</TableCell>
          </TableRow>
        </TableHead>
        <TableBody>
          {topRatedMovies.map((movie, rankingIndex) => (
            <TableRow key={movie.movieId}>
              <TableCell>{rankingIndex + 1}</TableCell>
              <TableCell sx={{ fontWeight: 700 }}>{movie.title}</TableCell>
              <TableCell>
                <AverageStars averageStars={movie.averageStars} ratingCount={movie.ratingCount} />
              </TableCell>
            </TableRow>
          ))}
        </TableBody>
      </Table>
    </TableContainer>
  )
}

export default function TopRatedMoviesPage() {
  const { view: topRatedMovies, errorMessage } = useRemoteView(fetchTopRatedMovies)

  return (
    <Stack spacing={3}>
      <Typography variant="h4" component="h1">
        Películas mejor calificadas
      </Typography>
      {errorMessage && <Alert severity="error">{errorMessage}</Alert>}
      {!errorMessage && !topRatedMovies && <LoadingIndicator />}
      {topRatedMovies && <TopRatedMoviesTable topRatedMovies={topRatedMovies} />}
    </Stack>
  )
}
