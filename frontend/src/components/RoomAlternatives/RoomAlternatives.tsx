import { useEffect, useState } from 'react'
import { Link } from 'react-router-dom'
import { searchRooms } from '../../API/rooms'
import type { Room } from '../../types/room'
import './RoomAlternatives.css'

const MAX_ALTERNATIVES = 3

export interface RoomAlternativesProps {
  /** The room that is not available; it is never suggested. */
  room: Room
  startTime: string
  endTime: string
  attendees: number
}

/**
 * Other rooms that are free in the requested window and big enough (feature 031). Rooms in the same building come
 * first. Selecting one opens its booking page with the window pre-filled. Silent when the search fails or finds nothing
 * beyond the standard conflict message.
 */
export function RoomAlternatives({ room, startTime, endTime, attendees }: RoomAlternativesProps) {
  const [rooms, setRooms] = useState<Room[] | null>(null)

  useEffect(() => {
    let ignore = false
    const query = new URLSearchParams({ from: startTime, to: endTime, minPersons: String(attendees) })
    searchRooms(query).then(
      (found) => {
        if (ignore) return
        const others = found.filter((candidate) => candidate.id !== room.id)
        const sameBuilding = others.filter((candidate) => candidate.building.id === room.building.id)
        const elsewhere = others.filter((candidate) => candidate.building.id !== room.building.id)
        setRooms([...sameBuilding, ...elsewhere].slice(0, MAX_ALTERNATIVES))
      },
      () => { if (!ignore) setRooms([]) },
    )
    return () => { ignore = true }
  }, [room.id, room.building.id, startTime, endTime, attendees])

  if (rooms === null) return <p className="room-alternatives-loading">Alternativen werden gesucht…</p>
  if (rooms.length === 0) {
    return <p className="room-alternatives-empty">Für diesen Zeitraum ist aktuell kein anderer passender Raum frei.</p>
  }
  const params = new URLSearchParams({ start: startTime, end: endTime })
  return (
    <section className="room-alternatives" aria-label="Freie Alternativen">
      <h3>Stattdessen frei im gewünschten Zeitraum</h3>
      <ul>
        {rooms.map((candidate) => (
          <li key={candidate.id}>
            <Link to={`/rooms/${candidate.id}?${params.toString()}`}>{candidate.name}</Link>
            <span className="room-alternatives-location">
              {' '}· {candidate.building.name}, {candidate.floor.name}
            </span>
          </li>
        ))}
      </ul>
    </section>
  )
}
