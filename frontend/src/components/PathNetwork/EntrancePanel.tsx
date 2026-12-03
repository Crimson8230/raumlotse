import type { Entrance } from '../../types/directions'

interface Props {
  /** Null while the building has no entrance on this map. */
  entrance: Entrance | null
  canEdit: boolean
  /** Whether the path network is visible and editable: attaching needs a click on a waypoint. */
  canAttach: boolean
  placing?: boolean
  attaching?: boolean
  onPlace: (active: boolean) => void
  onAttach: (active: boolean) => void
  onDetach: () => void
  onRemove: () => void
}

/** The building entrance on this map: set, move, attach, detach and remove (feature 028). */
export function EntrancePanel({ entrance, canEdit, canAttach, placing, attaching, onPlace, onAttach, onDetach, onRemove }: Props) {
  return (
    <div>
      {canEdit && (placing || attaching) && (
        <p role="status">
          {placing ? 'Klicken Sie auf die Karte, um den Eingang zu setzen.' : 'Klicken Sie auf einen Wegpunkt, um den Eingang anzubinden.'}
        </p>
      )}
      {!entrance ? (
        <>
          <p>Auf dieser Karte ist kein Eingang gesetzt. Der Eingang eines Gebäudes liegt auf der Karte des Erdgeschosses.</p>
          {canEdit && (
            <button type="button" onClick={() => onPlace(!placing)}>
              {placing ? 'Abbrechen' : 'Eingang setzen'}
            </button>
          )}
        </>
      ) : (
        <>
          <p>
            <strong>Eingang</strong>: {entrance.attached ? 'angebunden' : 'nicht am Wegenetz angebunden'}
          </p>
          {canEdit && !canAttach && !entrance.attached && <p>Zum Anbinden „Wegenetz anzeigen“ einschalten.</p>}
          {canEdit && (
            <p>
              <button type="button" onClick={() => onPlace(!placing)}>
                {placing ? 'Abbrechen' : 'Eingang verschieben'}
              </button>{' '}
              {entrance.attached ? (
                <button type="button" onClick={onDetach}>Eingang vom Wegenetz lösen</button>
              ) : (
                <button type="button" disabled={!canAttach} onClick={() => onAttach(!attaching)}>
                  {attaching ? 'Abbrechen' : 'Eingang anbinden'}
                </button>
              )}{' '}
              <button type="button" onClick={onRemove}>Eingang entfernen</button>
            </p>
          )}
        </>
      )}
    </div>
  )
}
