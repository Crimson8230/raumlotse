import { useEffect, useState } from 'react'
import type { FormEvent } from 'react'
import { listBuildings } from '../API/buildings'
import { listFloors } from '../API/floors'
import { createFloorDisplay, deleteFloorDisplay, listFloorDisplays } from '../API/floorDisplayAdmin'
import { formatApiError } from '../API/client'
import type { FloorDisplay, PathStatus } from '../types/floorDisplay'
import type { Building, Floor } from '../types/room'
import { ErrorMessage, Field } from '../components/ui'
import { FloorDisplayTokenPanel } from '../components/FloorDisplay/FloorDisplayTokenPanel'

const PATH_LABELS: Record<PathStatus, string> = {
  OK: 'Standort und Wege vollständig',
  NOT_PLACED: 'Noch nicht auf der Karte platziert: keine Richtungen und Wegzeiten',
  NOT_ATTACHED: 'Nicht am Wegenetz angebunden: keine Richtungen und Wegzeiten',
  NO_ORIENTATION: 'Marker liegt auf dem Wegpunkt: keine Richtung bestimmbar',
  SCALE_MISSING: 'Kartenmaßstab fehlt: keine Wegzeiten',
}

/** Floor displays (feature 027): create a display per floor, issue its token, see whether directions work. */
export default function FloorDisplaysAdminPage() {
  const [buildings, setBuildings] = useState<Building[]>([])
  const [floors, setFloors] = useState<Floor[]>([])
  const [buildingId, setBuildingId] = useState('')
  const [floorId, setFloorId] = useState('')
  const [displays, setDisplays] = useState<FloorDisplay[]>([])
  const [name, setName] = useState('')
  const [nameError, setNameError] = useState<string | null>(null)
  const [error, setError] = useState<string | null>(null)
  const [deleting, setDeleting] = useState<string | null>(null)
  const [reloadKey, setReloadKey] = useState(0)

  useEffect(() => {
    let ignore = false
    listBuildings('active').then(
      (list) => { if (!ignore) setBuildings(list) },
      (e: unknown) => { if (!ignore) setError(formatApiError(e)) },
    )
    return () => { ignore = true }
  }, [])

  useEffect(() => {
    if (!buildingId) return
    let ignore = false
    listFloors(buildingId, 'active').then(
      (list) => { if (!ignore) setFloors(list) },
      (e: unknown) => { if (!ignore) setError(formatApiError(e)) },
    )
    return () => { ignore = true }
  }, [buildingId])

  useEffect(() => {
    if (!floorId) return
    let ignore = false
    listFloorDisplays(floorId).then(
      (list) => { if (!ignore) setDisplays(list) },
      (e: unknown) => { if (!ignore) setError(formatApiError(e)) },
    )
    return () => { ignore = true }
  }, [floorId, reloadKey])

  async function create(event: FormEvent) {
    event.preventDefault()
    if (!name.trim()) {
      setNameError('Name ist ein Pflichtfeld.')
      return
    }
    setNameError(null)
    setError(null)
    try {
      await createFloorDisplay(floorId, name.trim())
      setName('')
      setReloadKey((k) => k + 1)
    } catch (e) {
      setError(formatApiError(e))
    }
  }

  async function remove(id: string) {
    setError(null)
    try {
      await deleteFloorDisplay(id)
      setDeleting(null)
      setReloadKey((k) => k + 1)
    } catch (e) {
      setError(formatApiError(e))
    }
  }

  return (
    <main id="inhalt">
      <h1>Etagen-Displays</h1>
      <p>
        Ein Etagen-Display zeigt auf einem Bildschirm alle Räume einer Etage. Damit es Richtungen und Wegzeiten angeben
        kann, wird es auf der Karte platziert und am Wegenetz angebunden („Karten bearbeiten“ → Ebene „Displays“).
      </p>
      {error && <ErrorMessage>{error}</ErrorMessage>}

      <p>
        <label htmlFor="fd-building">Haus</label>{' '}
        <select id="fd-building" value={buildingId} onChange={(e) => { setBuildingId(e.target.value); setFloorId(''); setFloors([]); setDisplays([]) }}>
          <option value="">Bitte wählen</option>
          {buildings.map((b) => <option key={b.id} value={b.id}>{b.name}</option>)}
        </select>{' '}
        <label htmlFor="fd-floor">Etage</label>{' '}
        <select id="fd-floor" value={floorId} disabled={!buildingId} onChange={(e) => { setFloorId(e.target.value); setDisplays([]) }}>
          <option value="">Bitte wählen</option>
          {floors.map((f) => <option key={f.id} value={f.id}>{f.name}</option>)}
        </select>
      </p>

      {floorId && (
        <>
          <form onSubmit={(e) => void create(e)} noValidate>
            <Field label="Name des Displays" error={nameError ?? undefined}>
              {(props) => <input {...props} value={name} maxLength={80} onChange={(e) => setName(e.target.value)} />}
            </Field>
            <button type="submit" className="btn-primary">Display anlegen</button>
          </form>

          {displays.length === 0 && <p>Auf dieser Etage gibt es noch kein Display.</p>}
          <ul className="plain-list">
            {displays.map((d) => (
              <li key={d.id}>
                <h2>{d.name}</h2>
                <p>{PATH_LABELS[d.pathStatus]}</p>
                <FloorDisplayTokenPanel displayId={d.id} displayName={d.name} />
                {deleting === d.id ? (
                  <div role="group" aria-label="Löschen bestätigen">
                    <p>Das Display samt Zugang, Kartenposition und Wegeanbindung wird gelöscht.</p>
                    <button type="button" onClick={() => void remove(d.id)}>Ja, löschen</button>{' '}
                    <button type="button" onClick={() => setDeleting(null)}>Abbrechen</button>
                  </div>
                ) : (
                  <button type="button" onClick={() => setDeleting(d.id)}>Display löschen</button>
                )}
              </li>
            ))}
          </ul>
        </>
      )}
    </main>
  )
}
