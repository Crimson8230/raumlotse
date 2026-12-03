import { useEffect, useState } from 'react'
import { createDisplayToken, getDisplayToken, revokeDisplayToken } from '../../API/displayAdmin'
import { formatApiError } from '../../API/client'
import { formatDateTime } from '../../utils/date'
import type { DisplayTokenStatus } from '../../types/displayAdmin'
import { ErrorMessage } from '../ui'

type Confirm = 'rotate' | 'revoke' | null

/**
 * Display access of one room (feature 026): create, renew and revoke the display token. The secret is shown only in
 * the response that creates it. TRMNL displays do not need it; they are paired with the room under "Displays".
 */
export function RoomDisplayTokenPanel({ roomId, roomName }: { roomId: string; roomName: string }) {
  const [status, setStatus] = useState<DisplayTokenStatus | null>(null)
  const [secret, setSecret] = useState<string | null>(null)
  const [confirm, setConfirm] = useState<Confirm>(null)
  const [error, setError] = useState<string | null>(null)
  const [busy, setBusy] = useState(false)

  useEffect(() => {
    let ignore = false
    getDisplayToken(roomId).then(
      (s) => { if (!ignore) setStatus(s) },
      (e: unknown) => { if (!ignore) setError(formatApiError(e)) },
    )
    return () => { ignore = true }
  }, [roomId])

  async function create() {
    setBusy(true)
    setError(null)
    try {
      const created = await createDisplayToken(roomId)
      setSecret(created.token ?? null)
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
      await revokeDisplayToken(roomId)
      setStatus({ active: false })
      setSecret(null)
      setConfirm(null)
    } catch (e) {
      setError(formatApiError(e))
    } finally {
      setBusy(false)
    }
  }

  const kioskUrl = secret ? `${window.location.origin}/display/sign#token=${secret}` : ''

  return (
    <section className="panel" aria-labelledby="display-access-title">
      <h2 id="display-access-title">Display-Zugang</h2>
      <p>
        Mit einem Zugangstoken zeigt ein Browser das Türschild von {roomName}. TRMNL-Displays brauchen es nicht: Sie
        werden unter „Displays“ dem Raum zugeordnet.
      </p>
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
            <label htmlFor="display-secret">Zugangstoken (nur jetzt sichtbar)</label>{' '}
            <input id="display-secret" readOnly value={secret} size={48} />{' '}
            <button type="button" onClick={() => void navigator.clipboard?.writeText(secret)}>Kopieren</button>
          </p>
          <p>
            <label htmlFor="display-url">Adresse für ein Display im Browser</label>{' '}
            <input id="display-url" readOnly value={kioskUrl} size={64} />
          </p>
          <button type="button" onClick={() => setSecret(null)}>Schließen</button>
        </div>
      )}

      {confirm === 'rotate' && (
        <div role="group" aria-label="Erneuern bestätigen">
          <p>Das alte Token wird sofort ungültig. Zugeordnete TRMNL-Displays laufen weiter.</p>
          <button type="button" disabled={busy} onClick={() => void create()}>Ja, erneuern</button>{' '}
          <button type="button" onClick={() => setConfirm(null)}>Abbrechen</button>
        </div>
      )}
      {confirm === 'revoke' && (
        <div role="group" aria-label="Widerrufen bestätigen">
          <p>Alle Displays dieses Raums zeigen danach „Nicht autorisiert“, bis der Zugang neu erzeugt wird.</p>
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
