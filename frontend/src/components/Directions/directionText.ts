import type { DirectionsReason, DirectionStep } from '../../types/directions'

const REASONS: Record<DirectionsReason, string> = {
  NO_ENTRANCE: 'Kein Eingang festgelegt.',
  ENTRANCE_NOT_ATTACHED: 'Der Eingang ist nicht an das Wegenetz angebunden.',
  ROOM_NOT_ATTACHED: 'Der Raum ist nicht an das Wegenetz angebunden.',
  SCALE_MISSING: 'Für die Karte fehlt der Maßstab.',
  NOT_CONNECTED: 'Kein Weg gefunden: Eingang und Raum sind nicht verbunden.',
  NO_ACCESSIBLE_ROUTE: 'Kein barrierefreier Weg gefunden.',
}

export function reasonText(reason: DirectionsReason): string {
  return REASONS[reason]
}

/** Whole meters; a distance above zero never shows as "0 m". */
export function meters(value: number | null | undefined): string {
  const v = value ?? 0
  const rounded = v > 0 ? Math.max(1, Math.round(v)) : 0
  return `${rounded.toLocaleString('de-DE')} m`
}

/** First step of every route. */
export function enterBuildingText(buildingName: string): string {
  return `${buildingName} betreten`
}

const SIDE = { LEFT: 'links', RIGHT: 'rechts' } as const

/** One step as a full German sentence. */
export function stepSentence(step: DirectionStep): string {
  switch (step.type) {
    case 'WALK':
      if (step.direction === 'LEFT' || step.direction === 'RIGHT') {
        return `Biegen Sie ${SIDE[step.direction]} ab und gehen Sie ${meters(step.meters)}.`
      }
      return `Gehen Sie ${meters(step.meters)} geradeaus.`
    case 'FLOOR_CHANGE': {
      const how = step.connectionType === 'ELEVATOR' ? 'den Aufzug' : 'die Treppe'
      return `Nehmen Sie ${how} „${step.connectionName ?? ''}“ in die Etage „${step.targetFloorName ?? ''}“.`
    }
    case 'ARRIVE':
      return step.doorSide ? `Der Raum ${step.roomName} liegt ${SIDE[step.doorSide]}.` : `Sie haben ${step.roomName} erreicht.`
  }
}

/** One step as keywords. */
export function stepKeyword(step: DirectionStep): string {
  switch (step.type) {
    case 'WALK':
      if (step.direction === 'LEFT' || step.direction === 'RIGHT') return `${SIDE[step.direction]}, ${meters(step.meters)}`
      return `${meters(step.meters)} geradeaus`
    case 'FLOOR_CHANGE':
      return `${step.connectionType === 'ELEVATOR' ? 'Aufzug' : 'Treppe'} → ${step.targetFloorName}`
    case 'ARRIVE':
      return step.doorSide ? `${step.roomName} ${SIDE[step.doorSide]}` : `${step.roomName}`
  }
}

/** Walking time in whole minutes, rounded up; below one minute it says so. */
export function formatMinutes(seconds: number): string {
  if (seconds < 60) return 'unter 1 Minute'
  const minutes = Math.ceil(seconds / 60)
  return minutes === 1 ? '1 Minute' : `${minutes} Minuten`
}
