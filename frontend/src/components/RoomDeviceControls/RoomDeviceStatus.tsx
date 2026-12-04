import { useEffect, useState } from 'react'
import { formatApiError } from '../../API/client'
import { getRoomStatus } from '../../API/roomStatus'
import type { DeviceStates } from '../../types/checkIn'
import { ErrorMessage } from '../ui'
import './RoomDeviceControls.css'

/** Read-only state of the room's automated devices, visible to everyone who may read the room. */
export function RoomDeviceStatus({ roomId, hint }: { roomId: string; hint?: string }) {
  const [result, setResult] = useState<{ roomId: string; devices?: DeviceStates; error?: string } | null>(null)

  useEffect(() => {
    let ignore = false
    getRoomStatus(roomId).then(
      (status) => { if (!ignore) setResult({ roomId, devices: status.devices }) },
      (err) => { if (!ignore) setResult({ roomId, error: formatApiError(err) }) },
    )
    return () => { ignore = true }
  }, [roomId])

  const current = result?.roomId === roomId ? result : null
  if (!current) return <section className="panel" aria-label="Gerätestatus"><p className="status-loading">Gerätestatus wird geladen…</p></section>
  if (current.error || !current.devices) return <section className="panel" aria-label="Gerätestatus"><ErrorMessage>{current.error ?? 'Gerätestatus nicht verfügbar.'}</ErrorMessage></section>
  const { lighting, ventilation, door } = current.devices
  const rows: [string, string][] = [
    ['Beleuchtung', lighting ? 'An' : 'Aus'],
    ['Lüftung', ventilation ? 'An' : 'Aus'],
    ['Tür', door === 'UNLOCKED' ? 'Entriegelt' : 'Verriegelt'],
  ]
  return (
    <section className="panel room-device-controls" aria-label="Gerätestatus">
      <h2>Gerätestatus</h2>
      <div className="room-device-grid">
        {rows.map(([name, text]) => (
          <article key={name} className="room-device-card"><h3>{name}</h3><p>{text}</p></article>
        ))}
      </div>
      {hint && <p className="device-unavailable">{hint}</p>}
    </section>
  )
}
