import { useLocation } from 'react-router-dom'
import { ApiError } from '../API/client'
import { getDoorSignByToken } from '../API/doorSign'
import { DoorSign } from '../components/DoorSign/DoorSign'
import { useDoorSignFeed } from './useDoorSignFeed'

function tokenFromHash(hash: string): string | null {
  const value = new URLSearchParams(hash.replace(/^#/, '')).get('token')
  return value && value.trim() ? value.trim() : null
}

/**
 * Door sign by display token for a kiosk browser (feature 026), route /display/sign#token=…. The token is read from
 * the URL fragment, which is never sent to a server or written to access logs; no session is needed.
 */
export default function DoorSignPage() {
  const token = tokenFromHash(useLocation().hash)
  const state = useDoorSignFeed(token ? () => getDoorSignByToken(token) : null, token ?? '')

  if (!token) {
    return (
      <main id="inhalt">
        <p role="alert" className="status-error">Kein Zugangstoken in der Adresse.</p>
      </main>
    )
  }
  if (state.status === 'error') {
    const denied = state.error instanceof ApiError && state.error.status === 401
    return (
      <main id="inhalt">
        <p role="alert" className="status-error">
          {denied ? 'Nicht autorisiert: Der Zugang dieses Displays ist ungültig oder wurde widerrufen.' : 'Rauminformationen sind nicht verfügbar.'}
        </p>
      </main>
    )
  }
  if (state.status === 'loading') {
    return (
      <main id="inhalt">
        <p className="status-loading">Raumanzeige wird geladen…</p>
      </main>
    )
  }
  return <DoorSign sign={state.sign} />
}
