import type { Entrance } from '../../types/directions'
import type { Waypoint } from '../../types/pathNetwork'
import './EntranceLayer.css'

interface Props {
  entrance: Entrance
  /** Waypoints of the shown path network (when visible): an attached entrance gets a line to its waypoint. */
  waypoints?: Waypoint[]
  active?: boolean
}

/** Marker of the building entrance on the map, in the map plane's coordinate space (feature 028). Additive overlay. */
export function EntranceLayer({ entrance, waypoints, active }: Props) {
  const waypoint = entrance.waypointId ? waypoints?.find((w) => w.id === entrance.waypointId) : undefined
  return (
    <>
      <svg className="entrance-layer__lines" viewBox="0 0 1 1" preserveAspectRatio="none" aria-hidden="true">
        {waypoint && (
          <line x1={entrance.x} y1={entrance.y} x2={waypoint.x} y2={waypoint.y} className="entrance-layer__line"
            vectorEffect="non-scaling-stroke" />
        )}
      </svg>
      <span
        className={`entrance-marker${active ? ' entrance-marker--active' : ''}`}
        style={{ left: `${entrance.x * 100}%`, top: `${entrance.y * 100}%` }}
        role="img"
        aria-label="Gebäudeeingang"
      >
        <span aria-hidden="true">⇥</span>
        <span className="entrance-marker__label">Eingang</span>
      </span>
    </>
  )
}
