import { Check, Minus } from 'lucide-react'
import { useEffect, useRef, useState, type ReactNode } from 'react'
import { Link, useNavigate, useSearchParams } from 'react-router'
import { fromQuery, playsGames, rememberAsk, RESOLUTIONS, toQuery, type Ask, type Kind, type Recommendation, type Suggested } from '../advisor'
import { api } from '../api'
import { hasStoredBuild, storeBuild, typeOf, slotsOf } from '../build'
import { useI18n } from '../i18n'
import type { Part, PartType } from '../parts'
import { HowWeCalculate, rounded } from '../Performance'
import { Confirm, Loading, PageHead, Problem, WithParts } from '../ui'
import { useCaptcha } from '../useCaptcha'

const PART_ROWS: PartType[] = ['CPU', 'GPU', 'RAM', 'STORAGE', 'MOTHERBOARD', 'PSU', 'CASE', 'COOLER']

export function Results() {
  const { t, money, list } = useI18n()
  const [params] = useSearchParams()
  const ask = fromQuery(params.toString())
  const query = toQuery(ask)
  const captcha = useCaptcha('generate', true)
  const [answer, setAnswer] = useState<Recommendation>()
  const [error, setError] = useState<unknown>()
  const [attempt, setAttempt] = useState(0)
  const send = useRef(captcha.send)
  send.current = captcha.send

  useEffect(() => {
    const asked = fromQuery(query)
    let current = true
    setAnswer(undefined)
    setError(undefined)
    rememberAsk(asked)
    send.current(headers => api<Recommendation>('POST', '/recommendations', asked, headers))
      .then(a => { if (current) setAnswer(a) }, e => { if (current) setError(e) })
    return () => { current = false }
  }, [query, attempt])

  const count = answer?.builds.length
  const budget = money(ask.budget)
  const title = count === undefined ? t('results.searching', { budget })
    : count === 0 ? t('results.none', { budget }) : t(`results.title${count as 1 | 2 | 3}`, { budget })
  const picked = ask.games.length > 0 ? answer?.builds[0]?.games.map(g => g.name) : undefined
  const about = !playsGames(ask.use) ? t(`use.${ask.use}`)
    : t(picked ? 'results.aboutGames' : 'results.about', {
        use: t(`use.${ask.use}`), resolution: RESOLUTIONS.find(([key]) => key === ask.resolution)![1],
        target: ask.target, games: list(picked ?? []),
      })

  return (
    <main>
      <PageHead title={title} lead={`${about}.${count ? ` ${t('results.checked')}` : ''}`}>
        <Link className="btn ghost" to="/">{t('results.change')}</Link>
      </PageHead>
      <div className="wrap band">
        {captcha.widget}
        {error !== undefined ? <Problem error={error} retry={() => setAttempt(n => n + 1)} />
          : !answer ? !captcha.asking && <Loading />
          : answer.builds.length > 0 ? <WithParts>{parts => <Builds ask={ask} builds={answer.builds} parts={parts} />}</WithParts>
          : <NothingFits ask={ask} minimum={answer.minimum} />}
      </div>
    </main>
  )
}

function NothingFits({ ask, minimum }: { ask: Ask; minimum: number | null }) {
  const { t, money } = useI18n()
  if (minimum === null) return <p>{t('results.noParts')}</p>
  const enough = Math.ceil(minimum / 10) * 10
  return (
    <div className="nothing">
      <p>{t('results.minimum', { minimum: money(minimum) })}</p>
      <Link className="btn" to={`/results?${toQuery({ ...ask, budget: enough })}`}>{t('results.tryWith', { budget: money(enough) })}</Link>
    </div>
  )
}

function Builds({ ask, builds, parts }: { ask: Ask; builds: Suggested[]; parts: Part[] }) {
  const { t, money, message, list } = useI18n()
  const navigate = useNavigate()
  const [replacing, setReplacing] = useState<Suggested>()

  const highlighted = builds.find(b => b.kinds.includes('BALANCED')) ?? builds.at(-1)
  const nameOf = (kinds: Kind[]) => {
    const names = list(kinds.map(k => t(`kind.${k}`).toLowerCase()))
    return names[0].toUpperCase() + names.slice(1)
  }

  function customize(build: Suggested) {
    storeBuild(build.parts, t('results.buildName', { kind: nameOf(build.kinds), budget: money(ask.budget) }))
    navigate('/configurator')
  }
  // Another suggestion from this page can be replaced without asking; the visitor's own work cannot
  const start = (build: Suggested) =>
    hasStoredBuild(builds.map(b => b.parts)) ? setReplacing(build) : customize(build)

  const games = builds[0].games
  const rows: { label: string; className?: string; cell(build: Suggested): ReactNode }[] = [
    {
      label: t('results.why'),
      cell: b => (
        <ul className="why">
          {b.reasons.map(m => <li key={m.code}><Check aria-hidden="true" />{message(m)}</li>)}
          {b.drawbacks.map(m => <li key={m.code} className="con"><Minus aria-label={t('results.drawback')} />{message(m)}</li>)}
        </ul>
      ),
    },
    ...games.map((game, i) => ({
      label: `${game.name}, FPS`,
      cell: (b: Suggested) => <Fps fps={b.games[i].fps} target={b.games[i].target} />,
    })),
    ...PART_ROWS.map(type => ({
      label: t(`type.${type}`),
      cell: (b: Suggested) => {
        const slots = slotsOf(b.parts)
        const ids = Object.entries(slots).filter(([slot]) => typeOf(slot as never) === type).map(([, id]) => id)
        const part = parts.find(p => p.id === ids[0])
        if (!part) return <span className="hint">{type === 'GPU' && ids.length === 0 ? t('results.integrated') : t('msg.COMPONENT_NOT_FOUND')}</span>
        return <>{ids.length > 1 && `${ids.length} × `}<Link to={`/catalog/${part.id}`}>{part.name}</Link></>
      },
    })),
  ]

  return (
    <>
      <div className="results" style={{ '--columns': builds.length, '--rows': rows.length + 2 } as object}>
        {/* The same labels are inside every column for phones and screen readers */}
        <div className="labels" aria-hidden="true">
          <div className="top" />
          {rows.map(row => <div key={row.label}>{row.label}</div>)}
          <div className="foot" />
        </div>
        {builds.map(build => {
          const name = nameOf(build.kinds)
          const left = Math.round((ask.budget - build.price) * 100) / 100
          return (
            <article key={name} className={build === highlighted ? 'pick' : ''} aria-label={name}>
              <div className="top">
                <h2>{name}</h2>
                <div className="price">{money(build.price)}</div>
                <span className="hint">{left > 0 ? t('results.left', { left: money(left) }) : t('results.exact')}</span>
              </div>
              {rows.map(row => <div key={row.label}><span className="label">{row.label}</span>{row.cell(build)}</div>)}
              <div className="foot">
                <button className={`btn ${build === highlighted ? '' : 'ghost'}`} aria-label={`${t('results.customize')}: ${name}`}
                  onClick={() => start(build)}>{t('results.customize')}</button>
              </div>
            </article>
          )
        })}
      </div>
      {games.length > 0 && (
        <>
          <p className="hint results-note">{t('results.note', { target: ask.target })}</p>
          <HowWeCalculate />
        </>
      )}
      <details>
        <summary>{t('results.how')}</summary>
        <p>{t('results.how1')}</p>
        <p>{t(playsGames(ask.use) ? 'results.how2games' : 'results.how2')}</p>
        <p>{t('results.how3')}</p>
      </details>
      {replacing && (
        <Confirm text={t('results.replaceAsk')} yes={t('results.replaceYes')} onClose={() => setReplacing(undefined)}
          onYes={() => customize(replacing)} />
      )}
    </>
  )
}

/** A number with a bar; the line across the bar is the target. */
function Fps({ fps, target }: { fps: number; target: number }) {
  // Rounding up must not make a miss look like a hit
  const shown = fps < target && rounded(fps) >= target ? fps : rounded(fps)
  return (
    <>
      <b className="fps-number">{shown}</b>
      <div className="fps-bar"><i className={fps >= target ? 'ok' : ''} style={{ width: `${Math.min(100, (fps / target) * 60)}%` }} /></div>
    </>
  )
}
