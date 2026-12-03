import type { RoomDeviceKind } from '../types/roomDevice'

/** German names of the devices switched by a check-in (features 014 and 029). */
export const DEVICE_NAMES = { LIGHTING: 'Licht', VENTILATION: 'Lüftung', DOOR: 'Tür' } as const

/** The warning shown when devices did not acknowledge the switching, or `null` when all did. */
export function failedDevicesMessage(failed: readonly Exclude<RoomDeviceKind, 'PROJECTOR'>[] | undefined): string | null {
  if (!failed || failed.length === 0) return null
  return `Folgende Geräte konnten nicht geschaltet werden: ${failed.map((kind) => DEVICE_NAMES[kind]).join(', ')}`
}
