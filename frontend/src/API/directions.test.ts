import { beforeEach, describe, expect, it, vi } from 'vitest'
import { apiRequest } from './client'
import { getRoomDirections } from './directions'

vi.mock('./client', () => ({ apiRequest: vi.fn() }))
const request = vi.mocked(apiRequest)

beforeEach(() => vi.resetAllMocks())

describe('directions API', () => {
  it('reads the directions with and without the accessible-only option', async () => {
    request.mockResolvedValue({ roomId: 'r1', accessibleOnly: false, available: false, reason: 'NO_ENTRANCE', steps: [] })
    await getRoomDirections('r1')
    expect(request).toHaveBeenCalledWith('/api/rooms/r1/directions?accessibleOnly=false')
    await getRoomDirections('r1', true)
    expect(request).toHaveBeenLastCalledWith('/api/rooms/r1/directions?accessibleOnly=true')
  })

  it('parses steps of every type', async () => {
    request.mockResolvedValue({
      roomId: 'r1',
      accessibleOnly: false,
      available: true,
      distanceMeters: 16,
      walkingSeconds: 28,
      steps: [
        { type: 'WALK', floorName: 'EG', direction: 'STRAIGHT', meters: 10 },
        { type: 'FLOOR_CHANGE', floorName: 'EG', connectionType: 'STAIRS', connectionName: 'Treppe A', targetFloorName: '1. OG' },
        { type: 'ARRIVE', floorName: '1. OG', roomName: 'B.201', doorSide: 'LEFT' },
      ],
    })
    const result = await getRoomDirections('r1')
    expect(result.available).toBe(true)
    expect(result.steps).toHaveLength(3)
  })

  it('rejects an unknown step type', async () => {
    request.mockResolvedValue({ roomId: 'r1', accessibleOnly: false, available: true, steps: [{ type: 'FLY', floorName: 'EG' }] })
    await expect(getRoomDirections('r1')).rejects.toThrow()
  })
})
