import StarIcon from '@mui/icons-material/Star'
import Alert from '@mui/material/Alert'
import Box from '@mui/material/Box'
import Button from '@mui/material/Button'
import Card from '@mui/material/Card'
import Chip from '@mui/material/Chip'
import CircularProgress from '@mui/material/CircularProgress'
import Dialog from '@mui/material/Dialog'
import DialogActions from '@mui/material/DialogActions'
import DialogContent from '@mui/material/DialogContent'
import DialogContentText from '@mui/material/DialogContentText'
import DialogTitle from '@mui/material/DialogTitle'
import Snackbar from '@mui/material/Snackbar'
import Stack from '@mui/material/Stack'
import Typography from '@mui/material/Typography'
import { useCallback, useEffect, useState } from 'react'
import { useLocation } from 'react-router'
import { cancelTicketPurchase, fetchCustomerTickets } from '../api/cinemaApi.ts'
import { useRemoteView } from '../api/useRemoteView.ts'
import type { CustomerTicketView } from '../api/views.ts'
import LoadingIndicator from '../components/LoadingIndicator.tsx'
import MovieRatingDialog from '../components/MovieRatingDialog.tsx'
import { useActiveCustomer } from '../customers/activeCustomerContext.ts'
import { formatDayAndTime, formatUsd, isInThePast, screeningFormatLabels } from '../formatting/formatters.ts'

const pollingIntervalInMilliseconds = 1000
const pollingTimeoutInMilliseconds = 15000

interface RecentPurchase {
  ticketPurchaseId: string
  customerId: number
}

function TicketCard({
  ticket,
  onCancel,
  onRate,
}: {
  ticket: CustomerTicketView
  onCancel: () => void
  onRate: () => void
}) {
  const isConfirmed = ticket.status === 'CONFIRMED'
  const hasStarted = isInThePast(ticket.startsAt)

  return (
    <Card sx={{ padding: 2, opacity: isConfirmed ? 1 : 0.6 }}>
      <Stack
        direction="row"
        useFlexGap
        spacing={2}
        sx={{ justifyContent: 'space-between', alignItems: 'center', flexWrap: 'wrap' }}
      >
        <Box>
          <Typography variant="h6" component="h2">
            {ticket.movieTitle}
          </Typography>
          <Typography variant="body2" color="textSecondary">
            {ticket.cinemaComplexName} · {ticket.auditoriumName} · {screeningFormatLabels[ticket.screeningFormat]}
          </Typography>
          <Typography variant="body2">{formatDayAndTime(ticket.startsAt)}</Typography>
          <Typography variant="body2">
            Butacas {ticket.seatCodes.join(', ')} · {formatUsd(ticket.total)}
          </Typography>
        </Box>
        <Stack direction="row" spacing={1} sx={{ alignItems: 'center' }}>
          <Chip
            label={isConfirmed ? 'Confirmada' : 'Cancelada'}
            color={isConfirmed ? 'secondary' : 'default'}
            size="small"
          />
          {isConfirmed && !hasStarted && (
            <Button color="error" onClick={onCancel}>
              Cancelar
            </Button>
          )}
          {isConfirmed && hasStarted && (
            <Button startIcon={<StarIcon />} onClick={onRate}>
              Calificar
            </Button>
          )}
        </Stack>
      </Stack>
    </Card>
  )
}

export default function CustomerTicketsPage() {
  const { customerId } = useActiveCustomer()
  const recentPurchase = useLocation().state as RecentPurchase | null
  const loadTickets = useCallback(() => fetchCustomerTickets(customerId), [customerId])
  const { view: tickets, errorMessage, refresh } = useRemoteView(loadTickets)
  const [hasPollingTimedOut, setHasPollingTimedOut] = useState(false)
  const [ticketToCancel, setTicketToCancel] = useState<CustomerTicketView | null>(null)
  const [ticketToRate, setTicketToRate] = useState<CustomerTicketView | null>(null)
  const [isCancelling, setIsCancelling] = useState(false)
  const [notification, setNotification] = useState<string | null>(null)

  const isRecentPurchaseMissing =
    recentPurchase?.customerId === customerId &&
    tickets !== null &&
    !tickets.some((ticket) => ticket.ticketPurchaseId === recentPurchase.ticketPurchaseId)
  const isProcessingPurchase = isRecentPurchaseMissing && !hasPollingTimedOut

  useEffect(() => {
    if (!isProcessingPurchase) {
      return
    }
    const pollingInterval = setInterval(refresh, pollingIntervalInMilliseconds)
    const pollingTimeout = setTimeout(() => setHasPollingTimedOut(true), pollingTimeoutInMilliseconds)
    return () => {
      clearInterval(pollingInterval)
      clearTimeout(pollingTimeout)
    }
  }, [isProcessingPurchase, refresh])

  async function confirmCancellation(ticket: CustomerTicketView) {
    setIsCancelling(true)
    try {
      await cancelTicketPurchase(ticket.ticketPurchaseId)
      setNotification('Compra cancelada. Las butacas quedaron libres.')
    } catch (error) {
      setNotification((error as Error).message)
    } finally {
      setIsCancelling(false)
      setTicketToCancel(null)
      refresh()
    }
  }

  function confirmRating() {
    setTicketToRate(null)
    setNotification('Gracias, tu calificación fue enviada.')
  }

  return (
    <Stack spacing={2}>
      <Typography variant="h4" component="h1">
        Mis entradas
      </Typography>
      {errorMessage && <Alert severity="error">{errorMessage}</Alert>}
      {isProcessingPurchase && (
        <Alert severity="info" icon={<CircularProgress size={20} />}>
          Procesando tu compra…
        </Alert>
      )}
      {isRecentPurchaseMissing && hasPollingTimedOut && (
        <Alert severity="warning">
          Tu compra está confirmada, pero todavía no aparece en la lista. Vuelve a revisar en unos minutos.
        </Alert>
      )}
      {!tickets && !errorMessage && <LoadingIndicator />}
      {tickets?.length === 0 && !isRecentPurchaseMissing && (
        <Alert severity="info">Este cliente todavía no tiene entradas.</Alert>
      )}
      {tickets?.map((ticket) => (
        <TicketCard
          key={ticket.ticketPurchaseId}
          ticket={ticket}
          onCancel={() => setTicketToCancel(ticket)}
          onRate={() => setTicketToRate(ticket)}
        />
      ))}
      {ticketToCancel && (
        <Dialog open onClose={() => setTicketToCancel(null)}>
          <DialogTitle>¿Cancelar esta compra?</DialogTitle>
          <DialogContent>
            <DialogContentText>
              {ticketToCancel.movieTitle}, butacas {ticketToCancel.seatCodes.join(', ')}. Las butacas volverán a estar a
              la venta.
            </DialogContentText>
          </DialogContent>
          <DialogActions>
            <Button onClick={() => setTicketToCancel(null)}>Conservar</Button>
            <Button color="error" loading={isCancelling} onClick={() => confirmCancellation(ticketToCancel)}>
              Cancelar compra
            </Button>
          </DialogActions>
        </Dialog>
      )}
      {ticketToRate && (
        <MovieRatingDialog
          ticket={ticketToRate}
          customerId={customerId}
          onClose={() => setTicketToRate(null)}
          onRated={confirmRating}
        />
      )}
      <Snackbar
        open={notification !== null}
        autoHideDuration={5000}
        onClose={() => setNotification(null)}
        message={notification}
      />
    </Stack>
  )
}
