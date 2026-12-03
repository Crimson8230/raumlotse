import { useState } from 'react'
import { ErrorMessage } from '../ui'
import { formatMinutes, reasonText, stepKeyword, stepSentence } from './directionText'
import { useRoomDirections } from './useRoomDirections'
import './RoomDirections.css'

/** "Weg vom Eingang": walking directions from the building entrance to the room, with time (feature 028). */
export function RoomDirections({ roomId }: { roomId: string }) {
  const [accessibleOnly, setAccessibleOnly] = useState(false)
  const [keywords, setKeywords] = useState(false)
  const { directions, error } = useRoomDirections(roomId, accessibleOnly)

  return (
    <section className="panel room-directions" aria-labelledby="room-directions-title">
      <h2 id="room-directions-title">Weg vom Eingang</h2>
      <div className="room-directions__options">
        <label>
          <input type="checkbox" checked={accessibleOnly} onChange={(e) => setAccessibleOnly(e.target.checked)} />{' '}
          Barrierefrei (nur Aufzüge)
        </label>
        <label>
          <input type="checkbox" checked={keywords} onChange={(e) => setKeywords(e.target.checked)} />{' '}
          Kurzform (Stichworte)
        </label>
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
