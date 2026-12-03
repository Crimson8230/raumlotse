import type { DoorSignData, DoorSignNeighbor, NeighborStatus } from '../../types/doorSign'
import { DoorSignQr } from '../DoorSignQr/DoorSignQr'
import { nextTime, stripPercent, timeRange, titleLayout } from './doorSignLogic'
import './DoorSign.css'

const STATUS_LABELS: Record<NeighborStatus, string> = { AVAILABLE: 'Frei', RESERVED: 'Reserviert', OCCUPIED: 'Belegt' }
const HOURS = [8, 10, 12, 14, 16, 18, 20]

function NeighborStrip({ side, neighbor }: { side: 'left' | 'right'; neighbor?: DoorSignNeighbor | null }) {
  const label = side === 'left' ? 'Nachbarraum links' : 'Nachbarraum rechts'
  const points = side === 'left' ? '26,0 26,32 0,16' : '0,0 0,32 26,16'
  return (
    <aside className={`door-sign__strip door-sign__strip--${side}`} aria-label={label}>
      <svg className="door-sign__arrow" width="26" height="32" viewBox="0 0 26 32" aria-hidden="true">
        <polygon points={points} fill={neighbor ? 'currentColor' : 'none'} stroke="currentColor" strokeWidth="2" />
      </svg>
      {neighbor && (
        <>
          <p className="door-sign__neighbor-name">{neighbor.name}</p>
          <p className="door-sign__status" data-status={neighbor.status}>{STATUS_LABELS[neighbor.status]}</p>
          {neighbor.eventTitle && <p className="door-sign__neighbor-title">{neighbor.eventTitle}</p>}
        </>
      )}
    </aside>
  )
}

/**
 * Door sign (feature 026) for the 800×480 e-ink board and for screens. Content comes from one feed; it shows no
 * clock, date or "Stand" text, no person data, device icons or actions. Readable without color: busy periods are
 * hatched, neighbor status is text plus pattern.
 */
export function DoorSign({ sign, now = new Date() }: { sign: DoorSignData; now?: Date }) {
  const layout = titleLayout(sign.room.name)
  const busyLabel = sign.day.length === 0 ? 'keine Belegung' : `belegt ${sign.day.map((b) => timeRange(b.start, b.end)).join(', ')}`
  return (
    <main id="inhalt" className="door-sign" data-testid="door-sign" aria-label={`Türschild ${sign.room.name}`}>
      <NeighborStrip side="left" neighbor={sign.neighbors?.left} />

      <div className="door-sign__main">
        <p className="door-sign__header">{sign.house} · {sign.floor}</p>

        <div className="door-sign__title-row" data-testid="door-sign-title-row">
          <h1
            className={`door-sign__title${layout.wrap ? ' door-sign__title--wrap' : ''}`}
            style={{ fontSize: `${layout.size}px` }}
          >
            {sign.room.name}
          </h1>
          <DoorSignQr link={sign.checkInUrl} roomName={sign.room.name} />
        </div>

        <section className="door-sign__now" aria-label="Jetzt">
          <p className="door-sign__now-head">
            <span className="door-sign__badge">JETZT</span>
            {sign.current && <span className="door-sign__time">{timeRange(sign.current.start, sign.current.end)}</span>}
          </p>
          {sign.current ? (
            <p className="door-sign__event">{sign.current.title ?? 'Belegt'}</p>
          ) : (
            <p className="door-sign__event door-sign__event--free">Frei</p>
          )}
        </section>

        <p className="door-sign__next" data-testid="door-sign-next">
          <strong>Danach</strong>{' '}
          {sign.next ? (
            <>
              <span className="door-sign__time">{nextTime(sign.next.start, now)}</span>{' '}
              <span>{sign.next.title ?? 'Belegt'}</span>
            </>
          ) : (
            <span>keine weitere Buchung</span>
          )}
        </p>

        <div className="door-sign__day">
          <div className="door-sign__strip-bar" role="img" aria-label={`Tagesverlauf 08 bis 20 Uhr: ${busyLabel}`}>
            {sign.day.map((b) => (
              <span
                key={`${b.start}-${b.end}`}
                className="door-sign__busy"
                data-busy
                style={{ left: `${stripPercent(b.start)}%`, width: `${stripPercent(b.end) - stripPercent(b.start)}%` }}
              />
            ))}
          </div>
          <div className="door-sign__hours" data-testid="door-sign-hours" aria-hidden="true">
            {HOURS.map((h) => <span key={h}>{String(h).padStart(2, '0')}</span>)}
          </div>
        </div>
      </div>

      <NeighborStrip side="right" neighbor={sign.neighbors?.right} />
    </main>
  )
}

