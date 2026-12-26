import { useRef, useState } from 'react'
import { ApiError } from './api'
import { captchaHeaders, showCheckbox } from './captcha'
import { useI18n } from './i18n'

type Headers = Record<string, string>

/**
 * Sends requests with a captcha token and shows the checkbox when the server asks for one.
 * Put `widget` on the page before the first `send`.
 *
 * @param optional for actions that work without Google: the server is told that its script did not load,
 *                 and lets the request through only if it cannot reach Google either
 */
export function useCaptcha(action: string, optional = false) {
  const { t, lang } = useI18n()
  const [asking, setAsking] = useState(false)
  const box = useRef<HTMLDivElement>(null)

  async function send<T>(request: (headers: Headers) => Promise<T>): Promise<T> {
    setAsking(false)
    let headers: Headers
    let blocked = false
    try {
      headers = await captchaHeaders(action, lang)
    } catch (e) {
      if (!optional) throw e
      blocked = true
      headers = { 'X-Captcha-V3': 'unavailable' }
    }
    try {
      return await request(headers)
    } catch (e) {
      const code = e instanceof ApiError ? e.code : ''
      if (blocked && code === 'CAPTCHA_FAILED') throw new ApiError(0, 'CAPTCHA_BLOCKED')
      if (code !== 'CAPTCHA_V2_REQUIRED') throw e
    }
    const token = await new Promise<string>((solved, failed) => {
      setAsking(true)
      // A checkbox can be drawn only once per element, so each request gets a new one
      const element = document.createElement('div')
      box.current?.replaceChildren(element)
      showCheckbox(element, lang, solved, () => failed(new ApiError(0, 'CAPTCHA_BLOCKED'))).catch(failed)
    })
    setAsking(false)
    return request({ 'X-Captcha-V2': token })
  }

  const widget = (
    <div className="robot" hidden={!asking}>
      <p role="status">{asking && t('login.robot')}</p>
      <div ref={box} />
    </div>
  )
  return { send, asking, widget, cancel: () => setAsking(false) }
}
