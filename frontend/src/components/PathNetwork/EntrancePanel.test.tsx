import { render, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import axe from 'axe-core'
import { describe, expect, it, vi } from 'vitest'
import type { Entrance } from '../../types/directions'
import { EntrancePanel } from './EntrancePanel'

const attached: Entrance = { id: 'e1', buildingId: 'b1', mapId: 'm1', x: 0.2, y: 0.5, waypointId: 'w1', attached: true }
const loose: Entrance = { ...attached, waypointId: null, attached: false }

function panel(entrance: Entrance | null, over: Partial<React.ComponentProps<typeof EntrancePanel>> = {}) {
  const handlers = { onPlace: vi.fn(), onAttach: vi.fn(), onDetach: vi.fn(), onRemove: vi.fn() }
  const view = render(<EntrancePanel entrance={entrance} canEdit canAttach {...handlers} {...over} />)
  return { ...handlers, ...view }
}

describe('EntrancePanel', () => {
  it('says there is no entrance on this map and offers to set it', async () => {
    const h = panel(null)
    expect(screen.getByText(/kein Eingang gesetzt/)).toBeInTheDocument()
    expect(screen.getByText(/Erdgeschoss/)).toBeInTheDocument()
    await userEvent.click(screen.getByRole('button', { name: 'Eingang setzen' }))
    expect(h.onPlace).toHaveBeenCalledWith(true)
  })

  it('names the attachment state in words', () => {
    const { unmount } = panel(attached)
    expect(screen.getByText(/angebunden/)).toBeInTheDocument()
    expect(screen.queryByText(/nicht am Wegenetz angebunden/)).not.toBeInTheDocument()
    unmount()
    panel(loose)
    expect(screen.getByText(/nicht am Wegenetz angebunden/)).toBeInTheDocument()
  })

  it('moves, attaches, detaches and removes through callbacks', async () => {
    const h = panel(loose)
    await userEvent.click(screen.getByRole('button', { name: 'Eingang verschieben' }))
    expect(h.onPlace).toHaveBeenCalledWith(true)
    await userEvent.click(screen.getByRole('button', { name: 'Eingang anbinden' }))
    expect(h.onAttach).toHaveBeenCalledWith(true)
    await userEvent.click(screen.getByRole('button', { name: 'Eingang entfernen' }))
    expect(h.onRemove).toHaveBeenCalled()
  })

  it('offers to detach an attached entrance', async () => {
    const h = panel(attached)
    await userEvent.click(screen.getByRole('button', { name: 'Eingang vom Wegenetz lösen' }))
    expect(h.onDetach).toHaveBeenCalled()
    expect(screen.queryByRole('button', { name: 'Eingang anbinden' })).not.toBeInTheDocument()
  })

  it('cancels a running placement or attachment', async () => {
    const h = panel(loose, { placing: true })
    await userEvent.click(screen.getByRole('button', { name: 'Abbrechen' }))
    expect(h.onPlace).toHaveBeenCalledWith(false)
    expect(screen.getByRole('status')).toHaveTextContent('Klicken Sie auf die Karte')
  })

  it('disables attaching without a visible path network', () => {
    panel(loose, { canAttach: false })
    expect(screen.getByRole('button', { name: 'Eingang anbinden' })).toBeDisabled()
    expect(screen.getByText(/Wegenetz anzeigen/)).toBeInTheDocument()
  })

  it('offers no buttons to viewers', () => {
    panel(attached, { canEdit: false })
    expect(screen.queryByRole('button')).not.toBeInTheDocument()
  })

  it('has no structural accessibility violations', async () => {
    const { container } = panel(loose)
    const result = await axe.run(container, {
      runOnly: { type: 'rule', values: ['label', 'button-name', 'aria-valid-attr', 'aria-roles', 'duplicate-id'] },
    })
    expect(result.violations.map((v) => v.id)).toEqual([])
  })
})
