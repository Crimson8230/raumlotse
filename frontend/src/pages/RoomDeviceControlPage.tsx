import { Link, useParams } from 'react-router-dom'
import { useAdminMode } from '../auth/useAdminMode'
import { RoomDeviceControls } from '../components/RoomDeviceControls/RoomDeviceControls'
import { RoomDeviceStatus } from '../components/RoomDeviceControls/RoomDeviceStatus'

const NO_BOOKING_HINT = 'Schalten können Sie die Geräte nur während Ihrer aktiven Reservierung dieses Raums.'

/** Devices of a room (route /rooms/:roomId/devices): state for everyone, switching during the user's own active booking. */
export default function RoomDeviceControlPage() {
  const { roomId } = useParams<{ roomId: string }>()
  const { permissions } = useAdminMode()
  const mayControl = permissions.includes('OWN_ACTIVE_DEVICE_CONTROL')
  return (
    <main id="inhalt">
      <h1>Geräte</h1>
      {!roomId ? <p role="alert">Raum nicht gefunden.</p> : mayControl
        ? <RoomDeviceControls roomId={roomId} fallback={<RoomDeviceStatus roomId={roomId} hint={NO_BOOKING_HINT} />} />
        : <RoomDeviceStatus roomId={roomId} hint="Für das Schalten der Geräte fehlt Ihnen die Berechtigung." />}
      {roomId && <p className="page-back"><Link to={`/rooms/${roomId}`}>Zurück zum Raum</Link></p>}
    </main>
  )
}
