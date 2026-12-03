import { useEffect, useRef, useState } from 'react'
import { activateReservation, getReservationCheckInState } from '../../API/reservations'
import { formatApiError } from '../../API/client'
import { getRoomStatus } from '../../API/roomStatus'
import { ErrorMessage } from '../ui'
import { RoomDeviceIcons } from '../RoomDeviceIcons/RoomDeviceIcons'
import type { CheckInMethod, DeviceStates, ReservationCheckInState } from '../../types/checkIn'
import type { Reservation } from '../../types/reservation'
import { failedDevicesMessage } from '../../utils/deviceNames'
import { formatTime } from '../../utils/date'
import './DirectCheckInPrompt.css'

interface Props {
  /** The booking that has just been saved. */
  reservation: Reservation
  /** QR or NFC when the booking was started from the room's check-in page, otherwise the in-app check-in. */
  method?: CheckInMethod
  onDismiss: () => void
}

/**
 * "Direkt einchecken?" after a successful booking (feature 029). Only offered while check-in is possible for the new
 * booking; otherwise it states from when. Nothing is checked in without the explicit button press.
 */
export function DirectCheckInPrompt({ reservation, method, onDismiss }: Props) {
  const [state, setState] = useState<ReservationCheckInState | null>(null)
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState<string | null>(null)
  const [done, setDone] = useState<{ failedMessage: string | null; devices: DeviceStates | null } | null>(null)
  const headingRef = useRef<HTMLHeadingElement>(null)

  useEffect(() => {
    let ignore = false
    getReservationCheckInState(reservation.id).then(
      (loaded) => { if (!ignore) setState(loaded) },
      () => { /* The question is optional; without a state nothing is offered. */ },
    )
    return () => { ignore = true }
  }, [reservation.id])

  const asking = state?.canCheckInNow === true && !done
  useEffect(() => {
    if (asking) headingRef.current?.focus()
  }, [asking])

  async function checkIn() {
    setBusy(true)
    setError(null)
    try {
      const activated = await activateReservation(reservation.id, method)
      const devices = await getRoomStatus(reservation.roomId).then((status) => status.devices, () => null)
      setDone({ failedMessage: failedDevicesMessage(activated.failedDevices), devices })
    } catch (err) {
      setError(formatApiError(err))
    } finally {
      setBusy(false)
    }
  }

  if (!state) return null

  if (done) {
    return (
      <section className="direct-check-in panel" aria-label="Check-in">
        <p role="status">Anwesenheit bestätigt – der Raum ist jetzt belegt.</p>
        {done.devices && <RoomDeviceIcons devices={done.devices} />}
        {done.failedMessage && <p role="alert">{done.failedMessage}</p>}
      </section>
    )
  }

  if (!state.canCheckInNow) {
    if (!state.opensAt) return null
    return (
      <section className="direct-check-in panel" aria-label="Check-in">
        <p role="status">Check-in ab {formatTime(new Date(state.opensAt))} möglich</p>
      </section>
    )
  }

  return (
    <section className="direct-check-in panel" aria-labelledby="direct-check-in-title">
      <h2 id="direct-check-in-title" ref={headingRef} tabIndex={-1}>Direkt einchecken?</h2>
      <p>Damit wird die Buchung aktiv und Licht und Lüftung werden eingeschaltet.</p>
      <div className="direct-check-in-actions">
        <button type="button" className="btn-primary" onClick={() => void checkIn()} disabled={busy}>Jetzt einchecken</button>
        <button type="button" onClick={onDismiss} disabled={busy}>Später</button>
      </div>
      {error && <ErrorMessage>{error}</ErrorMessage>}
    </section>
  )
}
