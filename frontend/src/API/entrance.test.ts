import { beforeEach, describe, expect, it, vi } from 'vitest'
import { apiRequest } from './client'
import {
  deleteEntrance,
  deleteEntranceAttachment,
  getEntrance,
  putEntrance,
  putEntranceAttachment,
} from './entrance'

vi.mock('./client', () => ({ apiRequest: vi.fn() }))
const request = vi.mocked(apiRequest)

const entrance = { id: 'e1', buildingId: 'b1', mapId: 'm1', x: 0.1, y: 0.5, attached: false }

beforeEach(() => vi.resetAllMocks())

describe('entrance API', () => {
  it('reads the entrance of a map and maps 204 to null', async () => {
    request.mockResolvedValueOnce(entrance)
    expect(await getEntrance('m1')).toEqual(entrance)
    expect(request).toHaveBeenCalledWith('/api/maps/m1/entrance')
    request.mockResolvedValueOnce(undefined)
    expect(await getEntrance('m1')).toBeNull()
  })

  it('rejects a malformed entrance', async () => {
    request.mockResolvedValueOnce({ id: 'e1' })
    await expect(getEntrance('m1')).rejects.toThrow()
  })

  it('sets, attaches, detaches and removes the entrance', async () => {
    request.mockResolvedValue(entrance)
    await putEntrance('m1', { x: 0.2, y: 0.3 })
    expect(request).toHaveBeenLastCalledWith('/api/maps/m1/entrance', { method: 'PUT', body: JSON.stringify({ x: 0.2, y: 0.3 }) })
    await putEntranceAttachment('m1', 'w1')
    expect(request).toHaveBeenLastCalledWith('/api/maps/m1/entrance/path-attachment', {
      method: 'PUT',
      body: JSON.stringify({ waypointId: 'w1' }),
    })
    await deleteEntranceAttachment('m1')
    expect(request).toHaveBeenLastCalledWith('/api/maps/m1/entrance/path-attachment', { method: 'DELETE' })
    await deleteEntrance('m1')
    expect(request).toHaveBeenLastCalledWith('/api/maps/m1/entrance', { method: 'DELETE' })
  })
})
