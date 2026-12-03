import { readFileSync } from 'node:fs'
import { dirname, join } from 'node:path'
import { fileURLToPath } from 'node:url'
import { describe, expect, it } from 'vitest'

const here = dirname(fileURLToPath(import.meta.url))

describe('floor display styles (feature 027)', () => {
  for (const file of ['FloorDisplay.css', 'FloorDisplayLayer.css']) {
    it(`${file} uses design tokens only, no raw colors`, () => {
      const css = readFileSync(join(here, file), 'utf8')
      expect(css).not.toMatch(/#[0-9a-fA-F]{3,8}\b|rgba?\(|hsla?\(/)
      expect(css).toMatch(/var\(--color-/)
    })
  }

  it('turns the fade off for reduced motion', () => {
    const css = readFileSync(join(here, 'FloorDisplay.css'), 'utf8')
    expect(css).toMatch(/data-reduced-motion='true'\] \.floor-display__row \{ animation: none/)
  })
})
