import { useEffect, useState } from 'react'
import { createFloorDisplayToken, getFloorDisplayToken, revokeFloorDisplayToken } from '../../API/floorDisplayAdmin'
import { formatApiError } from '../../API/client'
import { formatDateTime } from '../../utils/date'
import type { FloorDisplayToken } from '../../types/floorDisplay'
import { ErrorMessage } from '../ui'

type Confirm = 'rotate' | 'revoke' | null

/**
 * Access of one floor display (feature 027): create, renew and revoke the token. The secret is shown only in the
 * response that creates it; the address for the kiosk browser carries it in the fragment, which no server sees.
 */
export function FloorDisplayTokenPanel({ displayId, displayName }: { displayId: string; displayName: string }) {
  const [status, setStatus] = useState<FloorDisplayToken | null>(null)
  const [secret, setSecret] = useState<string | null>(null)
  const [confirm, setConfirm] = useState<Confirm>(null)
  const [error, setError] = useState<string | null>(null)
  const [busy, setBusy] = useState(false)

  useEffect(() => {
    let ignore = false
    getFloorDisplayToken(displayId).then(
      (s) => { if (!ignore) setStatus(s) },
      (e: unknown) => { if (!ignore) setError(formatApiError(e)) },
    )
    return () => { ignore = true }
  }, [displayId])

  async function create() {
    setBusy(true)
    setError(null)
    try {
      const created = await createFloorDisplayToken(displayId)
      setSecret(created.secret ?? null)
      setStatus({ active: true, createdAt: created.createdAt })
      setConfirm(null)
    } catch (e) {
      setError(formatApiError(e))
    } finally {
      setBusy(false)
    }
  }

  async function revoke() {
    setBusy(true)
    setError(null)
    try {
      await revokeFloorDisplayToken(displayId)
      setStatus({ active: false })
      setSecret(null)
      setConfirm(null)
    } catch (e) {
      setError(formatApiError(e))
    } finally {
      setBusy(false)
    }
  }

  const kioskUrl = secret ? `${window.location.origin}/display/floor#token=${secret}` : ''
  const titleId = `floor-display-access-${displayId}`

  return (
    <section className="panel" aria-labelledby={titleId}>
      <h3 id={titleId}>Zugang von „{displayName}“</h3>
      {error && <ErrorMessage>{error}</ErrorMessage>}

      {status && (status.active ? (
        <p>
          Zugang aktiv{status.createdAt ? ` seit ${formatDateTime(status.createdAt)}` : ''}
          {status.lastUsedAt ? `, zuletzt benutzt ${formatDateTime(status.lastUsedAt)}` : ''}.
        </p>
      ) : (
        <p>Kein Zugang eingerichtet.</p>
      ))}

      {secret && (
        <div role="group" aria-label="Neuer Zugang">
          <p><strong>Das Token wird nur einmal angezeigt.</strong> Bitte jetzt sicher ablegen.</p>
          <p>
            <label htmlFor={`${titleId}-secret`}>Zugangstoken (nur jetzt sichtbar)</label>{' '}
            <input id={`${titleId}-secret`} readOnly value={secret} size={48} />{' '}
            <button type="button" onClick={() => void navigator.clipboard?.writeText(secret)}>Kopieren</button>
          </p>
          <p>
            <label htmlFor={`${titleId}-url`}>Adresse für den Kiosk-Browser</label>{' '}
            <input id={`${titleId}-url`} readOnly value={kioskUrl} size={64} />
          </p>
          <button type="button" onClick={() => setSecret(null)}>Schließen</button>
        </div>
      )}

      {confirm === 'rotate' && (
        <div role="group" aria-label="Erneuern bestätigen">
          <p>Das alte Token wird sofort ungültig. Das Display muss danach mit der neuen Adresse geöffnet werden.</p>
          <button type="button" disabled={busy} onClick={() => void create()}>Ja, erneuern</button>{' '}
          <button type="button" onClick={() => setConfirm(null)}>Abbrechen</button>
        </div>
      )}
      {confirm === 'revoke' && (
        <div role="group" aria-label="Widerrufen bestätigen">
          <p>Das Display zeigt danach „Nicht autorisiert“, bis ein neuer Zugang erzeugt wird.</p>
          <button type="button" disabled={busy} onClick={() => void revoke()}>Ja, widerrufen</button>{' '}
          <button type="button" onClick={() => setConfirm(null)}>Abbrechen</button>
        </div>
      )}

      {confirm === null && status && (
        <p>
          {status.active ? (
            <>
              <button type="button" disabled={busy} onClick={() => setConfirm('rotate')}>Zugang erneuern</button>{' '}
              <button type="button" disabled={busy} onClick={() => setConfirm('revoke')}>Zugang widerrufen</button>
            </>
          ) : (
            <button type="button" disabled={busy} onClick={() => void create()}>Zugang erzeugen</button>
          )}
        </p>
      )}
    </section>
  )
}
