import Alert from '@mui/material/Alert'
import Button from '@mui/material/Button'
import Dialog from '@mui/material/Dialog'
import DialogActions from '@mui/material/DialogActions'
import DialogContent from '@mui/material/DialogContent'
import DialogContentText from '@mui/material/DialogContentText'
import DialogTitle from '@mui/material/DialogTitle'
import Rating from '@mui/material/Rating'
import Stack from '@mui/material/Stack'
import { useState } from 'react'
import { rateMovie } from '../api/cinemaApi.ts'
import type { CustomerTicketView } from '../api/views.ts'

function describeStars(stars: number): string {
  return stars === 1 ? '1 estrella' : `${stars} estrellas`
}

export default function MovieRatingDialog({
  ticket,
  customerId,
  onClose,
  onRated,
}: {
  ticket: CustomerTicketView
  customerId: number
  onClose: () => void
  onRated: () => void
}) {
  const [stars, setStars] = useState<number | null>(null)
  const [isSubmitting, setIsSubmitting] = useState(false)
  const [errorMessage, setErrorMessage] = useState<string | null>(null)

  async function submitRating(selectedStars: number) {
    setIsSubmitting(true)
    setErrorMessage(null)
    try {
      await rateMovie(ticket.screeningId, customerId, selectedStars)
      onRated()
    } catch (error) {
      setErrorMessage((error as Error).message)
      setIsSubmitting(false)
    }
  }

  return (
    <Dialog open onClose={onClose}>
      <DialogTitle>Calificar {ticket.movieTitle}</DialogTitle>
      <DialogContent>
        <Stack spacing={2} sx={{ alignItems: 'center' }}>
          <DialogContentText>
            Elige de 1 a 5 estrellas. Si ya calificaste esta película, la nueva calificación reemplaza la anterior.
          </DialogContentText>
          <Rating
            name="movie-stars"
            size="large"
            value={stars}
            disabled={isSubmitting}
            getLabelText={describeStars}
            onChange={(_, selectedStars) => setStars(selectedStars)}
          />
          {errorMessage && <Alert severity="error">{errorMessage}</Alert>}
        </Stack>
      </DialogContent>
      <DialogActions>
        <Button onClick={onClose}>Cerrar</Button>
        <Button
          variant="contained"
          disabled={stars === null}
          loading={isSubmitting}
          onClick={() => stars !== null && submitRating(stars)}
        >
          Enviar calificación
        </Button>
      </DialogActions>
    </Dialog>
  )
}
