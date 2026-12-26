import { useEffect, useRef, useState, type FormEvent } from 'react'
import { Link, useNavigate, useSearchParams } from 'react-router'
import { api, ApiError } from '../api'
import { captchaHeaders, prepareCaptcha, showCheckbox } from '../captcha'
import { useData, type User } from '../data'
import { useI18n } from '../i18n'
import { PageHead, Problem } from '../ui'

/** Only addresses inside this site, so a crafted link cannot send people elsewhere after login. */
const safePath = (path: string | null) => path && /^\/(?![/\\])/.test(path) ? path : '/'

export function Login() {
  const { t, lang, message } = useI18n()
  const { user, setUser } = useData()
  const navigate = useNavigate()
  const [params] = useSearchParams()
  const registering = params.get('mode') === 'register'
  const next = safePath(params.get('next'))

  const [username, setUsername] = useState('')
  const [password, setPassword] = useState('')
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState<unknown>()
  const [robot, setRobot] = useState(false)
  const [captchaOn, setCaptchaOn] = useState(false)
  const box = useRef<HTMLDivElement>(null)
  const action = registering ? 'register' : 'login'

  useEffect(() => {
    prepareCaptcha(lang).then(setCaptchaOn, setError)
    // Google's script takes its language once, when it loads
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [])
  useEffect(() => { setError(undefined); setRobot(false) }, [registering])

  async function submit(checkboxToken?: string) {
    setBusy(true)
    setError(undefined)
    setRobot(false)
    try {
      const headers: Record<string, string> = checkboxToken ? { 'X-Captcha-V2': checkboxToken } : await captchaHeaders(action, lang)
      setUser(await api<User>('POST', `/auth/${action}`, { username: username.trim(), password }, headers))
      navigate(next, { replace: true })
    } catch (e) {
      if (e instanceof ApiError && e.code === 'CAPTCHA_V2_REQUIRED') setRobot(true)
      else setError(e)
    } finally {
      setBusy(false)
    }
  }
  const latestSubmit = useRef(submit)
  latestSubmit.current = submit

  useEffect(() => {
    if (!robot || !box.current) return
    // A checkbox can be drawn only once per element, so each request gets a new one
    const element = document.createElement('div')
    box.current.replaceChildren(element)
    showCheckbox(element, lang, token => void latestSubmit.current(token), () => setError(new ApiError(0, 'CAPTCHA_BLOCKED')))
      .catch(setError)
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [robot])

  const fields = error instanceof ApiError ? error.fields : {}
  const fieldError = (name: string) => fields[name] && <span className="field-error" id={`${name}-error`}>{message(fields[name])}</span>
  const other = new URLSearchParams({ ...(!registering && { mode: 'register' }), ...(params.has('next') && { next }) })

  return (
    <main>
      <PageHead title={t(registering ? 'login.registerTitle' : 'login.title')} lead={t('login.lead')} />
      <div className="wrap band">
        {user ? <p>{t('login.already', { name: user.username })}</p> : (
          <form className="login" onSubmit={(e: FormEvent) => { e.preventDefault(); void submit() }}>
            <label className="field">
              {t('login.username')}
              <input value={username} onChange={e => setUsername(e.target.value)} required autoComplete="username"
                minLength={registering ? 3 : undefined} maxLength={registering ? 32 : 100}
                aria-invalid={!!fields.username} aria-describedby="username-error username-hint" />
              {fieldError('username')}
              {registering && <small id="username-hint">{t('login.usernameHint')}</small>}
            </label>
            <label className="field">
              {t('login.password')}
              <input type="password" value={password} onChange={e => setPassword(e.target.value)} required
                autoComplete={registering ? 'new-password' : 'current-password'}
                minLength={registering ? 6 : undefined} maxLength={100}
                aria-invalid={!!fields.password} aria-describedby="password-error password-hint" />
              {fieldError('password')}
              {registering && <small id="password-hint">{t('login.passwordHint')}</small>}
            </label>
            {error !== undefined && Object.keys(fields).length === 0 && <Problem error={error} />}
            {robot && <p role="status">{t('login.robot')}</p>}
            <div ref={box} hidden={!robot} />
            <button className="btn" disabled={busy || robot}>
              {t(busy ? 'login.wait' : registering ? 'login.registerSubmit' : 'login.submit')}
            </button>
            <Link className="link" to={`/login?${other}`} replace>{t(registering ? 'login.toLogin' : 'login.toRegister')}</Link>
            {captchaOn && <small>{t('login.protected')} <Link to="/privacy">{t('footer.privacy')}</Link></small>}
          </form>
        )}
      </div>
    </main>
  )
}
