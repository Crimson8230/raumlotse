import { render, screen } from '@testing-library/react'
import { describe, expect, it } from 'vitest'
import { DoorSignQr } from './DoorSignQr'
import { qrLayout } from './qrLayout'

const SHORT_LINK = 'https://d111111abcdef8.cloudfront.net/api/c/AbCdEf'

describe('DoorSignQr', () => {
  it('uses 29 modules, at least 4 px per module and a quiet zone of 2 modules for a short link', () => {
    const layout = qrLayout(SHORT_LINK)
    expect(layout.modules).toBe(29)
    expect(layout.modulePx).toBeGreaterThanOrEqual(4)
    expect(layout.quietModules).toBeGreaterThanOrEqual(2)
    expect(layout.sizePx).toBe((29 + 4) * layout.modulePx)
  })

  it('renders an svg with whole-pixel size, crisp edges and an accessible name', () => {
    render(<DoorSignQr link={SHORT_LINK} roomName="Raum 2.14" />)
    const image = screen.getByRole('img', { name: /QR-Code für den Check-in in Raum 2\.14/ })
    const svg = image.querySelector('svg')!
    expect(svg).toHaveAttribute('width', '132')
    expect(svg).toHaveAttribute('shape-rendering', 'crispEdges')
    expect(svg.getAttribute('viewBox')).toBe('0 0 33 33')
    expect(svg.querySelectorAll('rect').length).toBeGreaterThan(50)
  })

  it('keeps 4 px per module for the longest short link', () => {
    expect(qrLayout('https://d111111abcdef8.cloudfront.net/api/c/AbCdEfXY').modulePx).toBeGreaterThanOrEqual(4)
  })
})
