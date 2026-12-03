import { apiRequest } from './client'
import type { DisplayDevice, DisplayTokenStatus } from '../types/displayAdmin'

export function getDisplayToken(roomId: string): Promise<DisplayTokenStatus> {
  return apiRequest<DisplayTokenStatus>(`/api/admin/rooms/${encodeURIComponent(roomId)}/display-token`)
}

/** Creates the room's display token or replaces the active one; the secret is in this response only. */
export function createDisplayToken(roomId: string): Promise<DisplayTokenStatus> {
  return apiRequest<DisplayTokenStatus>(`/api/admin/rooms/${encodeURIComponent(roomId)}/display-token`, { method: 'PUT' })
}

export function revokeDisplayToken(roomId: string): Promise<void> {
  return apiRequest<void>(`/api/admin/rooms/${encodeURIComponent(roomId)}/display-token`, { method: 'DELETE' })
}

export function listDisplayDevices(): Promise<DisplayDevice[]> {
  return apiRequest<DisplayDevice[]>('/api/admin/display-devices')
}

export function pairDisplayDevice(friendlyId: string, roomId: string): Promise<void> {
  return apiRequest<void>(`/api/admin/display-devices/${encodeURIComponent(friendlyId)}/room`, {
    method: 'PUT',
    body: JSON.stringify({ roomId }),
  })
}

export function unpairDisplayDevice(friendlyId: string): Promise<void> {
  return apiRequest<void>(`/api/admin/display-devices/${encodeURIComponent(friendlyId)}/room`, { method: 'DELETE' })
}
