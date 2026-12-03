import type { MapFloorDisplays } from '../../types/floorDisplay'
import type { Waypoint } from '../../types/pathNetwork'
import './FloorDisplayLayer.css'

interface Props {
  displays: MapFloorDisplays['placed']
  /** Waypoints of the shown path network (when visible): attached displays get a line to their waypoint. */
  waypoints?: Waypoint[]
  activeId?: string
}

/** Markers of floor displays on the map, in the map plane's coordinate space. Purely additive overlay (feature 027). */
export function FloorDisplayLayer({ displays, waypoints, activeId }: Props) {
  return (
    <>
      <svg className="floor-display-layer__lines" viewBox="0 0 1 1" preserveAspectRatio="none" aria-hidden="true">
        {displays.map((display) => {
          const waypoint = display.waypointId ? waypoints?.find((w) => w.id === display.waypointId) : undefined
          return waypoint ? (
            <line key={display.id} x1={display.x} y1={display.y} x2={waypoint.x} y2={waypoint.y}
              className="floor-display-layer__line" vectorEffect="non-scaling-stroke" />
          ) : null
        })}
      </svg>
      {displays.map((display) => (
        <span
          key={display.id}
          className={`floor-display-marker${display.id === activeId ? ' floor-display-marker--active' : ''}`}
          style={{ left: `${display.x * 100}%`, top: `${display.y * 100}%` }}
          role="img"
          aria-label={`Etagen-Display ${display.name}`}
        >
          <span aria-hidden="true">▣</span>
          <span className="floor-display-marker__label">{display.name}</span>
        </span>
      ))}
    </>
  )
}
