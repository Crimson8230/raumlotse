import { useEffect, useState } from 'react'
import type { FormEvent } from 'react'
import { listDisplayDevices, pairDisplayDevice, unpairDisplayDevice } from '../API/displayAdmin'
import { listRooms } from '../API/rooms'
import { formatApiError } from '../API/client'
import { formatDateTime } from '../utils/date'
import type { DisplayDevice, DisplayDeviceState } from '../types/displayAdmin'
import type { Room } from '../types/room'
import { DataTable, ErrorMessage, Field } from '../components/ui'

const STATE_LABELS: Record<DisplayDeviceState, string> = {
  UNPAIRED: 'Nicht zugeordnet',
  PAIRED: 'Zugeordnet',
  NOT_AUTHORIZED: 'Nicht autorisiert (Zugang des Raums widerrufen)',
}

/**
 * TRMNL displays (feature 026): a new device registers itself and shows a friendly ID; the administrator enters that
 * ID here and picks the room. The room's display token is created automatically.
 */
export default function DisplayDevicesPage() {
  const [devices, setDevices] = useState<DisplayDevice[] | null>(null)
  const [rooms, setRooms] = useState<Room[]>([])
  const [friendlyId, setFriendlyId] = useState('')
  const [roomId, setRoomId] = useState('')
  const [fieldErrors, setFieldErrors] = useState<{ friendlyId?: string; roomId?: string }>({})
  const [error, setError] = useState<string | null>(null)
  const [unpairing, setUnpairing] = useState<string | null>(null)
  const [busy, setBusy] = useState(false)

  const [reloadKey, setReloadKey] = useState(0)
  const reload = () => setReloadKey((k) => k + 1)

  useEffect(() => {
    let ignore = false
    listDisplayDevices().then(
      (list) => { if (!ignore) setDevices(list) },
      (e: unknown) => { if (!ignore) setError(formatApiError(e)) },
    )
    return () => { ignore = true }
  }, [reloadKey])

  useEffect(() => {
    let ignore = false
    listRooms().then(
      (list) => { if (!ignore) setRooms(list) },
      (e: unknown) => { if (!ignore) setError(formatApiError(e)) },
    )
    return () => { ignore = true }
  }, [])

  async function pair(event: FormEvent) {
    event.preventDefault()
    const errors: { friendlyId?: string; roomId?: string } = {}
    if (!friendlyId.trim()) errors.friendlyId = 'Kennung ist ein Pflichtfeld.'
    if (!roomId) errors.roomId = 'Raum ist ein Pflichtfeld.'
    setFieldErrors(errors)
    if (errors.friendlyId || errors.roomId) return
    setBusy(true)
    setError(null)
    try {
      await pairDisplayDevice(friendlyId.trim().toUpperCase(), roomId)
      setFriendlyId('')
      setRoomId('')
      reload()
    } catch (e) {
      setError(formatApiError(e))
    } finally {
      setBusy(false)
    }
  }

  async function unpair(id: string) {
    setBusy(true)
    setError(null)
    try {
      await unpairDisplayDevice(id)
      setUnpairing(null)
      reload()
    } catch (e) {
      setError(formatApiError(e))
    } finally {
      setBusy(false)
    }
  }

  return (
    <main id="inhalt">
      <h1>Displays</h1>
      <p>
        Ein neues TRMNL meldet sich selbst an und zeigt eine Kennung auf dem Bildschirm. Geben Sie die Kennung hier ein
        und wählen Sie den Raum, dessen Türschild das Display zeigen soll.
      </p>
      {error && <ErrorMessage>{error}</ErrorMessage>}

      <form onSubmit={(e) => void pair(e)} noValidate aria-label="Display einem Raum zuordnen">
        <p className="form-required-hint">Pflichtfelder sind mit „Pflichtfeld“ gekennzeichnet.</p>
        <Field label="Kennung" required hint="6 Zeichen, steht auf dem Display" error={fieldErrors.friendlyId}>
          {(control) => (
            <input {...control} type="text" required maxLength={6} autoComplete="off" value={friendlyId}
              onChange={(e) => setFriendlyId(e.target.value)} />
          )}
        </Field>
        <Field label="Raum" required error={fieldErrors.roomId}>
          {(control) => (
            <select {...control} required value={roomId} onChange={(e) => setRoomId(e.target.value)}>
              <option value="">Bitte wählen</option>
              {rooms.map((r) => (
                <option key={r.id} value={r.id}>{r.building.name} · {r.floor.name} · {r.name}</option>
              ))}
            </select>
          )}
        </Field>
        <button type="submit" className="btn-primary" disabled={busy}>Zuordnen</button>
      </form>

      {devices && devices.length === 0 && <p>Noch kein Display angemeldet.</p>}
      {devices && devices.length > 0 && (
        <DataTable
          caption="Displays"
          rows={devices}
          rowKey={(d) => d.friendlyId}
          rowHeader="friendlyId"
          emptyText="Noch kein Display angemeldet."
          columns={[
            { key: 'friendlyId', header: 'Kennung', cell: (d) => d.friendlyId, mono: true },
            { key: 'room', header: 'Raum', cell: (d) => (d.roomName ? `${d.house} · ${d.floor} · ${d.roomName}` : '–') },
            { key: 'state', header: 'Status', cell: (d) => STATE_LABELS[d.state] },
            { key: 'seen', header: 'Zuletzt gesehen', cell: (d) => (d.lastSeenAt ? formatDateTime(d.lastSeenAt) : '–') },
            { key: 'battery', header: 'Batterie', cell: (d) => (d.batteryVoltage != null ? `${d.batteryVoltage.toFixed(2).replace('.', ',')} V` : '–'), mono: true },
            {
              key: 'action',
              header: 'Aktion',
              cell: (d) =>
                d.state === 'UNPAIRED' ? (
                  <button type="button" aria-label={`Raum zuordnen für ${d.friendlyId}`}
                    onClick={() => { setFriendlyId(d.friendlyId); setFieldErrors({}) }}>Raum zuordnen</button>
                ) : unpairing === d.friendlyId ? (
                  <>
                    <button type="button" disabled={busy} onClick={() => void unpair(d.friendlyId)}>Ja, lösen</button>{' '}
                    <button type="button" onClick={() => setUnpairing(null)}>Abbrechen</button>
                  </>
                ) : (
                  <button type="button" aria-label={`Zuordnung lösen für ${d.friendlyId}`}
                    onClick={() => setUnpairing(d.friendlyId)}>Zuordnung lösen</button>
                ),
            },
          ]}
        />
      )}
    </main>
  )
}
