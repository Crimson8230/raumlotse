import { useEffect, useState } from 'react'
import { Link, useParams, useSearchParams } from 'react-router-dom'
import { checkIn, getCheckInPreview } from '../API/checkIn'
import { formatApiError } from '../API/client'
import { RoomDeviceIcons } from '../components/RoomDeviceIcons/RoomDeviceIcons'
import type { CheckInMethod, CheckInPreview, CheckInResult, SpontaneousBooking } from '../types/checkIn'
import { formatTime } from '../utils/date'
import { ErrorMessage } from '../components/ui'
import { failedDevicesMessage } from '../utils/deviceNames'

/**
 * Whether the room is free now and the way to book it (feature 029). The status is plain text; "Jetzt buchen" opens
 * the normal booking form with the times the server suggested, and only offers itself while the room is bookable.
 */
function RoomStatusSection({ roomId, spontaneous, method }: {
  roomId: string
  spontaneous: SpontaneousBooking | undefined
  method: CheckInMethod
}) {
  const normalBooking = <p><Link to={`/rooms/${roomId}`}>Raum jetzt buchen</Link></p>
  if (!spontaneous) return normalBooking
  if (!spontaneous.free && spontaneous.busyUntil) {
    return (
      <>
        <p role="status">Belegt bis {formatTime(new Date(spontaneous.busyUntil))}</p>
        {normalBooking}
      </>
    )
  }
  if (spontaneous.bookable && spontaneous.suggestedStart && spontaneous.suggestedEnd) {
    const query = new URLSearchParams({
      start: spontaneous.suggestedStart, end: spontaneous.suggestedEnd, via: method.toLowerCase(),
    })
    return (
      <>
        <p role="status">Der Raum ist frei</p>
        <p><Link className="btn-primary" to={`/rooms/${roomId}?${query.toString()}`}>Jetzt buchen</Link></p>
      </>
    )
  }
  return (
    <>
      <p role="status">Der Raum ist gleich belegt</p>
      {normalBooking}
    </>
  )
}

/**
 * On-site check-in (feature 014), opened from the room's QR code (`?method=qr`) or NFC tag (`?method=nfc`).
 * Nothing is confirmed on page load; the user presses the button so link previews cannot check a booking in.
 */
export default function CheckInPage() {
  const { roomId } = useParams<{ roomId: string }>()
  const [params] = useSearchParams()
  const method: CheckInMethod = params.get('method') === 'nfc' ? 'NFC' : 'QR'
  const [loaded, setLoaded] = useState<{ roomId: string; preview: CheckInPreview | null; error: string | null } | null>(null)
  const [result, setResult] = useState<CheckInResult | null>(null)
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState<string | null>(null)

  useEffect(() => {
    if (!roomId) return
    let ignore = false
    getCheckInPreview(roomId).then(
      (preview) => { if (!ignore) setLoaded({ roomId, preview, error: null }) },
      (err: unknown) => { if (!ignore) setLoaded({ roomId, preview: null, error: formatApiError(err) }) },
    )
    return () => { ignore = true }
  }, [roomId])

  async function confirm() {
    if (!roomId) return
    setBusy(true)
    setError(null)
    try {
      setResult(await checkIn(roomId, method))
    } catch (err) {
      setError(formatApiError(err))
    } finally {
      setBusy(false)
    }
  }

  if (!roomId) return <main id="inhalt"><p role="alert">Raum nicht gefunden.</p></main>
  if (!loaded || loaded.roomId !== roomId) return <main id="inhalt"><p className="status-loading">Check-in wird geladen…</p></main>
  if (!loaded.preview) return <main id="inhalt"><h1>Check-in</h1><ErrorMessage>{loaded.error}</ErrorMessage></main>

  const { preview } = loaded
  const booking = preview.reservation
  return (
    <main id="inhalt" className="check-in-page">
      <h1>Check-in: {preview.roomName}</h1>
      {booking && (
        <section className="panel" aria-label="Buchung">
          <p>{booking.reservedFor}</p>
          <p className="mono">{formatTime(new Date(booking.startTime))} – {formatTime(new Date(booking.endTime))}</p>
        </section>
      )}

      {result ? (
        <>
          <p role="status">{result.alreadyActive ? 'Die Buchung ist bereits in Nutzung.' : 'Anwesenheit bestätigt – der Raum ist jetzt belegt.'}</p>
          {result.devices && <RoomDeviceIcons devices={result.devices} />}
          {failedDevicesMessage(result.failedDevices) && <p role="alert">{failedDevicesMessage(result.failedDevices)}</p>}
        </>
      ) : (
        <>
          {preview.outcome === 'READY' && (
            <button type="button" onClick={() => void confirm()} disabled={busy}>Anwesenheit bestätigen</button>
          )}
          {preview.outcome === 'ALREADY_ACTIVE' && <p role="status">Die Buchung ist bereits in Nutzung.</p>}
          {preview.outcome === 'TOO_EARLY' && (preview.detail || preview.checkInOpensAt) && (
            <p role="status">
              {preview.detail ?? `Check-in ab ${formatTime(new Date(preview.checkInOpensAt as string))} möglich`}
            </p>
          )}
          {preview.outcome === 'EXPIRED' && (
            <p role="status">Die Buchung ist abgelaufen, weil nicht rechtzeitig eingecheckt wurde.</p>
          )}
          {preview.outcome === 'NO_MATCH' && (
            <p role="status">Für diesen Raum gibt es heute keine passende Buchung.</p>
          )}
          {(preview.outcome === 'NO_MATCH' || preview.outcome === 'TOO_EARLY' || preview.outcome === 'EXPIRED') && (
            <RoomStatusSection roomId={roomId} spontaneous={preview.spontaneous} method={method} />
          )}
        </>
      )}
      {error && <ErrorMessage>{error}</ErrorMessage>}
    </main>
  )
}
