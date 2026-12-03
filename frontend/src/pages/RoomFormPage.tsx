import { useEffect, useState } from 'react'
import { useNavigate, useParams } from 'react-router-dom'
import { RoomForm } from '../components/RoomForm/RoomForm'
import { getRoom } from '../API/rooms'
import type { Room } from '../types/room'
import { entityStatusLabel } from '../utils/labels'
import { ErrorMessage } from '../components/ui'
import { RoomDisplayTokenPanel } from '../components/RoomDisplayTokenPanel/RoomDisplayTokenPanel'

export default function RoomFormPage() {
  const { roomId } = useParams<{ roomId: string }>()
  const navigate = useNavigate()
  const [room, setRoom] = useState<Room | undefined>(undefined)
  const [loadError, setLoadError] = useState<string | null>(null)
  const [loading, setLoading] = useState(Boolean(roomId))

  useEffect(() => {
    if (!roomId) {
      return
    }
    let ignore = false
    getRoom(roomId).then(
      (loaded) => {
        if (!ignore) {
          setRoom(loaded)
          setLoading(false)
        }
      },
      () => {
        if (!ignore) {
          setLoadError('Dieser Raum wurde nicht gefunden.')
          setLoading(false)
        }
      },
    )
    return () => {
      ignore = true
    }
  }, [roomId])

  if (loading) {
    return (
      <main id="inhalt">
        <p className="status-loading">Wird geladen…</p>
      </main>
    )
  }

  if (loadError) {
    return (
      <main id="inhalt">
        <ErrorMessage>{loadError}</ErrorMessage>
      </main>
    )
  }

  return (
    <main id="inhalt">
      <h1>{room ? `${room.name} bearbeiten` : 'Neuer Raum'}</h1>
      {room && (
        <dl className="panel">
          <dt>Gebäude</dt>
          <dd>{room.building.name}</dd>
          <dt>Stockwerk</dt>
          <dd>{room.floor.name}</dd>
          <dt>Status</dt>
          <dd className={room.status === 'ACTIVE' ? 'status-active' : 'status-deactivated'}>{entityStatusLabel(room.status)}</dd>
        </dl>
      )}
      <RoomForm room={room} onSaved={(saved) => navigate(`/rooms/${saved.id}`)} />
      {room && <RoomDisplayTokenPanel roomId={room.id} roomName={room.name} />}
    </main>
  )
}
