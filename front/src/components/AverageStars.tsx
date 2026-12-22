import Rating from '@mui/material/Rating'
import Stack from '@mui/material/Stack'
import Typography from '@mui/material/Typography'
import { formatAverageStars, formatRatingCount } from '../formatting/formatters.ts'

export default function AverageStars({
  averageStars,
  ratingCount,
}: {
  averageStars: number
  ratingCount: number
}) {
  if (ratingCount === 0) {
    return (
      <Typography variant="body2" color="textSecondary">
        Sin calificaciones
      </Typography>
    )
  }
  return (
    <Stack direction="row" useFlexGap spacing={1} sx={{ alignItems: 'center', flexWrap: 'wrap' }}>
      <Rating
        value={averageStars}
        precision={0.1}
        size="small"
        readOnly
        getLabelText={() => `${formatAverageStars(averageStars)} de 5 estrellas`}
      />
      <Typography variant="body2" sx={{ fontWeight: 700 }}>
        {formatAverageStars(averageStars)}
      </Typography>
      <Typography variant="body2" color="textSecondary">
        {formatRatingCount(ratingCount)}
      </Typography>
    </Stack>
  )
}
