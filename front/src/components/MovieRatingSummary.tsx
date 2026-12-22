import Box from '@mui/material/Box'
import Skeleton from '@mui/material/Skeleton'
import Typography from '@mui/material/Typography'
import { useCallback } from 'react'
import { fetchMovieRating } from '../api/cinemaApi.ts'
import { useRemoteView } from '../api/useRemoteView.ts'
import AverageStars from './AverageStars.tsx'

export default function MovieRatingSummary({ movieId }: { movieId: number }) {
  const loadMovieRating = useCallback(() => fetchMovieRating(movieId), [movieId])
  const { view: movieRating, errorMessage } = useRemoteView(loadMovieRating)

  return (
    <Box sx={{ marginTop: 1 }}>
      {errorMessage && (
        <Typography variant="body2" color="error">
          No se pudo cargar la calificación
        </Typography>
      )}
      {!errorMessage && !movieRating && <Skeleton variant="text" width={180} />}
      {!errorMessage && movieRating && (
        <AverageStars averageStars={movieRating.averageStars} ratingCount={movieRating.ratingCount} />
      )}
    </Box>
  )
}
