import { useParams } from 'react-router-dom'
import { getRoomDoorSign } from '../API/doorSign'
import { DoorSign } from '../components/DoorSign/DoorSign'
import { useDoorSignFeed } from './useDoorSignFeed'

/** In-app door sign of a room (route /rooms/:roomId/display), same layout as the e-ink image (feature 026). */
export default function RoomDisplayPage() {
  const { roomId } = useParams<{ roomId: string }>()
  const state = useDoorSignFeed(roomId ? () => getRoomDoorSign(roomId) : null, roomId ?? '')

  if (!roomId || state.status === 'error') {
    return (
      <main id="inhalt">
        <p role="alert" className="status-error">Rauminformationen sind nicht verfügbar.</p>
      </main>
    )
  }
  if (state.status === 'loading') {
    return (
      <main id="inhalt">
        <p className="status-loading">Raumanzeige wird geladen…</p>
      </main>
    )
  }
  return <DoorSign sign={state.sign} />
}
