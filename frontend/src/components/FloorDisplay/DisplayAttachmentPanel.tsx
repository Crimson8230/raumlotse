import type { MapFloorDisplays, PathStatus } from '../../types/floorDisplay'

const STATUS: Record<PathStatus, string> = {
  OK: 'angebunden',
  NOT_PLACED: 'nicht platziert',
  NOT_ATTACHED: 'nicht am Wegenetz angebunden',
  NO_ORIENTATION: 'Marker liegt auf dem Wegpunkt',
  SCALE_MISSING: 'Kartenmaßstab fehlt',
}

interface Props {
  displays: MapFloorDisplays
  canEdit: boolean
  /** Whether the path network is visible and editable: attaching needs a click on a waypoint. */
  canAttach: boolean
  placingId?: string
  attachingId?: string
  onPlace: (id: string | undefined) => void
  onAttach: (id: string | undefined) => void
  onDetach: (id: string) => void
  onRemove: (id: string) => void
}

/** List of the floor's displays on this map with place, attach, detach and remove (feature 027). */
export function DisplayAttachmentPanel({ displays, canEdit, canAttach, placingId, attachingId, onPlace, onAttach, onDetach, onRemove }: Props) {
  if (displays.placed.length === 0 && displays.unplaced.length === 0) {
    return <p>Für die Etage dieser Karte gibt es kein Etagen-Display.</p>
  }
  return (
    <div>
      {canEdit && (placingId || attachingId) && (
        <p role="status">
          {placingId ? 'Klicken Sie auf die Karte, um das Display zu platzieren.' : 'Klicken Sie auf einen Wegpunkt, um das Display anzubinden.'}
        </p>
      )}
      {canEdit && !canAttach && displays.placed.length > 0 && (
        <p>Zum Anbinden „Wegenetz anzeigen“ einschalten.</p>
      )}
      <ul className="plain-list">
        {displays.placed.map((display) => (
          <li key={display.id}>
            <strong>{display.name}</strong>: {STATUS[display.pathStatus]}
            {canEdit && (
              <>
                {' '}
                <button type="button" onClick={() => onPlace(placingId === display.id ? undefined : display.id)}>
                  {placingId === display.id ? 'Abbrechen' : `Verschieben: ${display.name}`}
                </button>{' '}
                {display.waypointId ? (
                  <button type="button" onClick={() => onDetach(display.id)}>Vom Wegenetz lösen: {display.name}</button>
                ) : (
                  <button type="button" disabled={!canAttach} onClick={() => onAttach(attachingId === display.id ? undefined : display.id)}>
                    {attachingId === display.id ? 'Abbrechen' : `Anbinden: ${display.name}`}
                  </button>
                )}{' '}
                <button type="button" onClick={() => onRemove(display.id)}>Von der Karte entfernen: {display.name}</button>
              </>
            )}
          </li>
        ))}
        {displays.unplaced.map((display) => (
          <li key={display.id}>
            <strong>{display.name}</strong>: nicht platziert
            {canEdit && (
              <>
                {' '}
                <button type="button" onClick={() => onPlace(placingId === display.id ? undefined : display.id)}>
                  {placingId === display.id ? 'Abbrechen' : `Platzieren: ${display.name}`}
                </button>
              </>
            )}
          </li>
        ))}
      </ul>
    </div>
  )
}
