import { useState } from 'react'
import { ErrorMessage } from '../ui'
import { formatMinutes, reasonText, stepKeyword, stepSentence } from './directionText'
import { useRoomDirections } from './useRoomDirections'
import './RoomDirections.css'

/** "Wegbeschreibung": walking directions from the building entrance to the room, with time (feature 028). */
export function RoomDirections({ roomId }: { roomId: string }) {
  const [accessibleOnly, setAccessibleOnly] = useState(false)
  const [keywords, setKeywords] = useState(false)
  const { directions, error } = useRoomDirections(roomId, accessibleOnly)

  return (
    <section className="room-directions" aria-labelledby="room-directions-title">
      <div className="room-directions__head">
        <h2 id="room-directions-title">Wegbeschreibung</h2>
        <div className="room-directions__group" role="group" aria-label="Darstellung der Wegbeschreibung">
          <button type="button" aria-pressed={accessibleOnly} aria-label="Barrierefrei (nur Aufzüge)"
            onClick={() => setAccessibleOnly((value) => !value)}>
            Barrierefrei
          </button>
          <button type="button" aria-pressed={keywords} aria-label="Kurzform (Stichworte)"
            onClick={() => setKeywords((value) => !value)}>
            Kurzform
          </button>
        </div>
      </div>
      {error && <ErrorMessage>{error}</ErrorMessage>}
      {!error && !directions && <p role="status">Der Weg wird berechnet …</p>}
      {directions && !directions.available && <p>{directions.reason ? reasonText(directions.reason) : 'Kein Weg gefunden.'}</p>}
      {directions?.available && (
        <>
          <p className="room-directions__total">
            Gesamtstrecke: {(directions.distanceMeters ?? 0).toLocaleString('de-DE', { maximumFractionDigits: 1 })} m
            {' · '}ca. {formatMinutes(directions.walkingSeconds ?? 0)}
          </p>
          <ol className="room-directions__steps">
            {directions.steps.map((step, index) => (
              <li key={index}>{keywords ? stepKeyword(step) : stepSentence(step)}</li>
            ))}
          </ol>
        </>
      )}
    </section>
  )
}
