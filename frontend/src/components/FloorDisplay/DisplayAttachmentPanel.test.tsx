import { render, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { describe, expect, it, vi } from 'vitest'
import { DisplayAttachmentPanel } from './DisplayAttachmentPanel'
import { FloorDisplayLayer } from './FloorDisplayLayer'

const data = {
  placed: [
    { id: 'p1', name: 'Aufzugsflur', x: 0.5, y: 0.3, waypointId: 'w1', pathStatus: 'OK' as const },
    { id: 'p2', name: 'Treppe', x: 0.1, y: 0.1, pathStatus: 'NOT_ATTACHED' as const },
  ],
  unplaced: [{ id: 'u1', name: 'Lounge' }],
}

function panel(over: Partial<React.ComponentProps<typeof DisplayAttachmentPanel>> = {}) {
  const handlers = { onPlace: vi.fn(), onAttach: vi.fn(), onDetach: vi.fn(), onRemove: vi.fn() }
  render(<DisplayAttachmentPanel displays={data} canEdit canAttach {...handlers} {...over} />)
  return handlers
}

describe('DisplayAttachmentPanel', () => {
  it('names each display state in words', () => {
    panel()
    expect(screen.getByText(/: angebunden/)).toBeInTheDocument()
    expect(screen.getByText(/: nicht am Wegenetz angebunden/)).toBeInTheDocument()
    expect(screen.getByText('Lounge')).toBeInTheDocument()
  })

  it('places, attaches, detaches and removes through callbacks', async () => {
    const h = panel()
    await userEvent.click(screen.getByRole('button', { name: 'Platzieren: Lounge' }))
    expect(h.onPlace).toHaveBeenCalledWith('u1')
    await userEvent.click(screen.getByRole('button', { name: 'Anbinden: Treppe' }))
    expect(h.onAttach).toHaveBeenCalledWith('p2')
    await userEvent.click(screen.getByRole('button', { name: 'Vom Wegenetz lösen: Aufzugsflur' }))
    expect(h.onDetach).toHaveBeenCalledWith('p1')
    await userEvent.click(screen.getByRole('button', { name: 'Von der Karte entfernen: Aufzugsflur' }))
    expect(h.onRemove).toHaveBeenCalledWith('p1')
  })

  it('offers no buttons to viewers and disables attaching while the network is hidden', () => {
    panel({ canEdit: false })
    expect(screen.queryByRole('button')).not.toBeInTheDocument()
  })

  it('disables attaching without a visible path network', () => {
    panel({ canAttach: false })
    expect(screen.getByRole('button', { name: 'Anbinden: Treppe' })).toBeDisabled()
    expect(screen.getByText(/Wegenetz anzeigen/)).toBeInTheDocument()
  })
})

describe('FloorDisplayLayer', () => {
  it('shows a labeled marker per placed display', () => {
    render(<FloorDisplayLayer displays={data.placed} />)
    expect(screen.getByRole('img', { name: 'Etagen-Display Aufzugsflur' })).toHaveStyle({ left: '50%', top: '30%' })
    expect(screen.getByRole('img', { name: 'Etagen-Display Treppe' })).toBeInTheDocument()
  })
})
