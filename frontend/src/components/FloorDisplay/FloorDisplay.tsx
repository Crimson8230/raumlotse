import { useEffect, useLayoutEffect, useMemo, useRef, useState } from 'react'
import type { FloorDisplayFeed, FloorRoom } from '../../types/floorDisplay'
import { timeRange } from '../DoorSign/doorSignLogic'
import {
  clampPage,
  clockTime,
  dateLabel,
  directionView,
  paginate,
  rowsPerPage,
  sortRooms,
  statusText,
  wayText,
} from './floorDisplayLogic'
import './FloorDisplay.css'

/** Minimum height of one room row in px; the number of rows per page follows from the list height. */
const ROW_HEIGHT = 96

function usePrefersReducedMotion(): boolean {
  const [reduced, setReduced] = useState(() => window.matchMedia?.('(prefers-reduced-motion: reduce)').matches ?? false)
  useEffect(() => {
    const query = window.matchMedia?.('(prefers-reduced-motion: reduce)')
    if (!query) return
    const listener = () => setReduced(query.matches)
    query.addEventListener('change', listener)
    return () => query.removeEventListener('change', listener)
  }, [])
  return reduced
}

function Row({ room, showWay }: { room: FloorRoom; showWay: boolean }) {
  const title = room.current?.title ?? null
  const slot = room.current ?? null
  const next = room.next ?? null
  const view = room.route ? directionView(room.route.direction) : null
  return (
    <li className="floor-display__row" data-status={room.status}>
      <span className="floor-display__room">{room.name}</span>
      <span className="floor-display__status">{statusText(room.status)}</span>
      <span className="floor-display__event">
        {slot ? (
          <>
            <span className="floor-display__title">{title ?? 'Belegt'}</span>
            <span className="floor-display__time">{timeRange(slot.start, slot.end)}</span>
          </>
        ) : next ? (
          <span className="floor-display__time">Nächste Belegung {timeRange(next.start, next.end)}</span>
        ) : (
          <span className="floor-display__time">Keine Belegung geplant</span>
        )}
      </span>
      {showWay && (
        <span className="floor-display__way">
          {view ? (
            <>
              <span className="floor-display__arrow" aria-hidden="true">{view.arrow}</span>
              <span>
                <span className="floor-display__direction">{view.word}</span>
                <span className="floor-display__distance">{wayText(room.route)}</span>
              </span>
            </>
          ) : (
            <span className="floor-display__distance">–</span>
          )}
        </span>
      )}
    </li>
  )
}

/**
 * Floor overview for a kiosk screen (feature 027): all rooms of one floor with status, event title and walking
 * direction from the display's location. Pages turn on their own when the rooms do not fit on one screen.
 */
export function FloorDisplay({ feed, offline, intervalSeconds }: { feed: FloorDisplayFeed; offline: boolean; intervalSeconds: number }) {
  const listRef = useRef<HTMLDivElement>(null)
  const [perPage, setPerPage] = useState(8)
  const [page, setPage] = useState(0)
  const [now, setNow] = useState(() => new Date())
  const reduced = usePrefersReducedMotion()

  useEffect(() => {
    const timer = window.setInterval(() => setNow(new Date()), 15_000)
    return () => window.clearInterval(timer)
  }, [])

  useLayoutEffect(() => {
    const element = listRef.current
    if (!element) return
    const measure = () => setPerPage(rowsPerPage(element.clientHeight, ROW_HEIGHT))
    measure()
    if (typeof ResizeObserver === 'undefined') return
    const observer = new ResizeObserver(measure)
    observer.observe(element)
    return () => observer.disconnect()
  }, [])

  const pages = useMemo(() => paginate(sortRooms(feed.rooms), perPage), [feed.rooms, perPage])
  const current = clampPage(page, pages.length)

  useEffect(() => {
    if (pages.length < 2) return
    const timer = window.setInterval(() => setPage((p) => (clampPage(p, pages.length) + 1) % pages.length), intervalSeconds * 1000)
    return () => window.clearInterval(timer)
  }, [pages.length, intervalSeconds])

  const showWay = feed.display.pathStatus === 'OK'
  const rows = pages[current] ?? []

  return (
    <main id="inhalt" className="floor-display" data-reduced-motion={reduced ? 'true' : 'false'}>
      <header className="floor-display__header">
        <div>
          <h1>{feed.buildingName} · {feed.floorName}</h1>
          <p className="floor-display__date">{dateLabel(now)}</p>
        </div>
        <p className="floor-display__clock" aria-label="Uhrzeit">{clockTime(now)}</p>
      </header>

      <div className="floor-display__list" ref={listRef}>
        {feed.rooms.length === 0 ? (
          <p className="floor-display__empty">Auf dieser Etage sind keine Räume eingerichtet.</p>
        ) : (
          <ul key={current} className="floor-display__rows">
            {rows.map((room) => <Row key={room.roomId} room={room} showWay={showWay} />)}
          </ul>
        )}
      </div>

      <footer className="floor-display__footer">
        <span>Stand {clockTime(new Date(feed.generatedAt))}</span>
        {offline && <span role="status" className="floor-display__offline">Verbindung unterbrochen</span>}
        {pages.length > 1 && <span aria-live="off">Seite {current + 1} von {pages.length}</span>}
        <span className="floor-display__legend">Sie befinden sich bei „{feed.display.name}“</span>
      </footer>
    </main>
  )
}
