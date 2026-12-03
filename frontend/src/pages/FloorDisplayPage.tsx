import { useLocation } from 'react-router-dom'
import { getFloorDisplayByToken } from '../API/floorDisplay'
import { FloorDisplay } from '../components/FloorDisplay/FloorDisplay'
import { parseFragment } from '../components/FloorDisplay/floorDisplayLogic'
import { useFloorDisplayFeed } from './useFloorDisplayFeed'

/**
 * Floor display by display token for a kiosk browser (feature 027), route /display/floor#token=…&interval=12&refresh=60. The
 * token is read from the URL fragment, which is never sent to a server or written to access logs; no session is needed.
 */
export default function FloorDisplayPage() {
  const { token, intervalSeconds, refreshSeconds } = parseFragment(useLocation().hash)
  const state = useFloorDisplayFeed(token ? () => getFloorDisplayByToken(token) : null, token ?? '', refreshSeconds)

  if (!token) {
    return <main id="inhalt"><p role="alert" className="status-error">Kein Zugangstoken in der Adresse.</p></main>
  }
  if (state.status === 'unauthorized') {
    return (
      <main id="inhalt">
        <p role="alert" className="status-error">Nicht autorisiert: Der Zugang dieses Displays ist ungültig oder wurde widerrufen.</p>
      </main>
    )
  }
  if (state.status === 'error') {
    return <main id="inhalt"><p role="alert" className="status-error">Die Etagenanzeige ist nicht verfügbar.</p></main>
  }
  if (state.status === 'loading') {
    return <main id="inhalt"><p className="status-loading">Etagenanzeige wird geladen…</p></main>
  }
  return <FloorDisplay feed={state.feed} offline={state.offline} intervalSeconds={intervalSeconds} />
}
