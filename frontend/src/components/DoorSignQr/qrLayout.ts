import QRCode from 'qrcode'

const BOX_PX = 132
const QUIET_MODULES = 2

export interface QrLayout {
  modules: number
  modulePx: number
  quietModules: number
  sizePx: number
}

export function createQr(link: string) {
  // Error correction M, but L if M would need more than the 29 modules of a short link.
  const m = QRCode.create(link, { errorCorrectionLevel: 'M' })
  return m.modules.size <= 29 ? m : QRCode.create(link, { errorCorrectionLevel: 'L' })
}

/** Whole pixels per module (at least 4 for the supported link length) and a quiet zone of 2 modules. */
export function qrLayout(link: string): QrLayout {
  const modules = createQr(link).modules.size
  const modulePx = Math.floor(BOX_PX / (modules + 2 * QUIET_MODULES))
  return { modules, modulePx, quietModules: QUIET_MODULES, sizePx: (modules + 2 * QUIET_MODULES) * modulePx }
}

