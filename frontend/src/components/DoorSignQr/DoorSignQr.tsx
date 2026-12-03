import './DoorSignQr.css'
import { createQr, qrLayout } from './qrLayout'

/**
 * QR code of the door sign (feature 026): inline SVG with whole-pixel modules and a white quiet zone, so that it stays
 * scannable on e-ink in 2 or 4 gray levels.
 */
export function DoorSignQr({ link, roomName }: { link: string; roomName: string }) {
  const qr = createQr(link)
  const layout = qrLayout(link)
  const total = layout.modules + 2 * layout.quietModules
  const cells: { x: number; y: number }[] = []
  for (let y = 0; y < layout.modules; y++) {
    for (let x = 0; x < layout.modules; x++) {
      if (qr.modules.get(x, y)) cells.push({ x: x + layout.quietModules, y: y + layout.quietModules })
    }
  }
  return (
    <div className="door-sign-qr" role="img" aria-label={`QR-Code für den Check-in in ${roomName}`}>
      <svg
        width={layout.sizePx}
        height={layout.sizePx}
        viewBox={`0 0 ${total} ${total}`}
        shapeRendering="crispEdges"
        aria-hidden="true"
      >
        <rect width={total} height={total} fill="white" />
        {cells.map((c) => (
          <rect key={`${c.x}-${c.y}`} x={c.x} y={c.y} width={1} height={1} fill="black" />
        ))}
      </svg>
    </div>
  )
}
