import { render, screen } from '@testing-library/react'
import { describe, expect, it } from 'vitest'
import type { Entrance } from '../../types/directions'
import { EntranceLayer } from './EntranceLayer'

const entrance: Entrance = { id: 'e1', buildingId: 'b1', mapId: 'm1', x: 0.25, y: 0.5, waypointId: 'w1', attached: true }

describe('EntranceLayer', () => {
  it('shows a labeled marker at the entrance position', () => {
    render(<EntranceLayer entrance={entrance} />)
    expect(screen.getByRole('img', { name: 'Gebäudeeingang' })).toHaveStyle({ left: '25%', top: '50%' })
  })

  it('draws a line to the attached waypoint only when the waypoint is known', () => {
    const { container, rerender } = render(<EntranceLayer entrance={entrance} />)
    expect(container.querySelector('line')).toBeNull()
    rerender(<EntranceLayer entrance={entrance} waypoints={[{ id: 'w1', mapId: 'm1', x: 0.4, y: 0.5 }]} />)
    expect(container.querySelector('line')).not.toBeNull()
  })

  it('marks the entrance while it is being placed', () => {
    render(<EntranceLayer entrance={entrance} active />)
    expect(screen.getByRole('img', { name: 'Gebäudeeingang' })).toHaveClass('entrance-marker--active')
  })
})
