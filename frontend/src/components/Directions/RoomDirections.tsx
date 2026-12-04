import { useState } from 'react'
import { ErrorMessage } from '../ui'
import { enterBuildingText, formatMinutes, meters, reasonText, stepKeyword, stepSentence } from './directionText'
import { useRoomDirections } from './useRoomDirections'
import './RoomDirections.css'

/** "3 Minuten" is an estimate ("ca. 3 Minuten"); "unter 1 Minute" already says so. */
const approx = (minutes: string) => (minutes.startsWith('unter') ? minutes : `ca. ${minutes}`)

/** "Wegbeschreibung": walking directions from the building entrance to the room, with time (feature 028). */
export function RoomDirections({ roomId, buildingName }: { roomId: string; buildingName?: string }) {
  const [accessibleOnly, setAccessibleOnly] = useState(false)
  const [keywords, setKeywords] = useState(false)
  const { directions, error } = useRoomDirections(roomId, accessibleOnly)

  return (
    <section className="room-directions" aria-labelledby="room-directions-title">
      <div className="room-directions__head">
        <h2 id="room-directions-title">Wegbeschreibung</h2>
        {directions?.available && (
          <span className="room-directions__total">
            {meters(directions.distanceMeters)}
            {' · '}{approx(formatMinutes(directions.walkingSeconds ?? 0))}
          </span>
        )}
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
          <ol className="room-directions__steps">
            {buildingName && <li>{enterBuildingText(buildingName)}</li>}
            {directions.steps.map((step, index) => (
              <li key={index}>{keywords ? stepKeyword(step) : stepSentence(step)}</li>
            ))}
          </ol>
        </>
      )}
    </section>
  )
}
