import { apiRequest } from './client'
import type { FloorDisplay, FloorDisplayToken } from '../types/floorDisplay'

export function listFloorDisplays(floorId: string): Promise<FloorDisplay[]> {
  return apiRequest<FloorDisplay[]>(`/api/admin/floors/${encodeURIComponent(floorId)}/displays`)
}

export function createFloorDisplay(floorId: string, name: string): Promise<FloorDisplay> {
  return apiRequest<FloorDisplay>(`/api/admin/floors/${encodeURIComponent(floorId)}/displays`, {
    method: 'POST',
    body: JSON.stringify({ name }),
  })
}

export function renameFloorDisplay(displayId: string, name: string): Promise<FloorDisplay> {
  return apiRequest<FloorDisplay>(`/api/admin/floor-displays/${encodeURIComponent(displayId)}`, {
    method: 'PUT',
    body: JSON.stringify({ name }),
  })
}

export function deleteFloorDisplay(displayId: string): Promise<void> {
  return apiRequest<void>(`/api/admin/floor-displays/${encodeURIComponent(displayId)}`, { method: 'DELETE' })
}

export function getFloorDisplayToken(displayId: string): Promise<FloorDisplayToken> {
  return apiRequest<FloorDisplayToken>(`/api/admin/floor-displays/${encodeURIComponent(displayId)}/token`)
}

/** Creates the display's token or replaces the active one; the secret is in this response only. */
export function createFloorDisplayToken(displayId: string): Promise<FloorDisplayToken> {
  return apiRequest<FloorDisplayToken>(`/api/admin/floor-displays/${encodeURIComponent(displayId)}/token`, { method: 'PUT' })
}

export function revokeFloorDisplayToken(displayId: string): Promise<void> {
  return apiRequest<void>(`/api/admin/floor-displays/${encodeURIComponent(displayId)}/token`, { method: 'DELETE' })
}
