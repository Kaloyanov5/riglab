import { api, ApiError } from './api'
import type { Lang } from './i18n'

interface Grecaptcha {
  ready(callback: () => void): void
  execute(siteKey: string, options: { action: string }): Promise<string>
  render(element: HTMLElement, options: { sitekey: string; callback(token: string): void; 'error-callback'(): void }): number
}
declare global { interface Window { grecaptcha?: Grecaptcha } }

export interface CaptchaKeys { v3SiteKey: string; v2SiteKey: string }

let keys: Promise<CaptchaKeys | null> | undefined
let script: Promise<Grecaptcha> | undefined

/** The site keys, or null when the check is turned off on the server. */
function loadKeys() {
  keys ??= api<{ captcha?: CaptchaKeys }>('GET', '/config').then(c => c.captcha ?? null)
  keys.catch(() => { keys = undefined })
  return keys
}

function loadScript(siteKey: string, lang: Lang) {
  script ??= new Promise<Grecaptcha>((resolve, reject) => {
    const failed = () => reject(new ApiError(0, 'CAPTCHA_BLOCKED'))
    const element = document.createElement('script')
    element.src = `https://www.google.com/recaptcha/api.js?render=${siteKey}&hl=${lang}`
    element.onload = () => window.grecaptcha ? window.grecaptcha.ready(() => resolve(window.grecaptcha!)) : failed()
    element.onerror = failed
    document.head.append(element)
    setTimeout(failed, 10_000)
  })
  script.catch(() => { script = undefined })
  return script
}

/** Loads Google's script, only on the page that needs it. Returns false when the check is off. */
export async function prepareCaptcha(lang: Lang) {
  const k = await loadKeys()
  if (k) await loadScript(k.v3SiteKey, lang)
  return k !== null
}

/** The invisible check. Tokens last two minutes and work once, so ask for one right before sending. */
export async function captchaHeaders(action: string, lang: Lang): Promise<Record<string, string>> {
  const k = await loadKeys()
  if (!k) return {}
  const google = await loadScript(k.v3SiteKey, lang)
  try {
    return { 'X-Captcha-V3': await google.execute(k.v3SiteKey, { action }) }
  } catch {
    throw new ApiError(0, 'CAPTCHA_BLOCKED')
  }
}

/** The "I'm not a robot" checkbox, shown when the server asks for it. */
export async function showCheckbox(element: HTMLElement, lang: Lang, solved: (token: string) => void, failed: () => void) {
  const k = await loadKeys()
  if (!k) return
  const google = await loadScript(k.v3SiteKey, lang)
  google.render(element, { sitekey: k.v2SiteKey, callback: solved, 'error-callback': failed })
}
