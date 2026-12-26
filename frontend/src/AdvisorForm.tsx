import { useEffect, useState, type FormEvent, type ReactNode } from 'react'
import { useNavigate } from 'react-router'
import { lastAsk, MAX_BUDGET, MAX_GAMES, MIN_BUDGET, playsGames, rememberAsk, RESOLUTIONS, TARGETS, toQuery, USES, type Game } from './advisor'
import { api } from './api'
import { useI18n } from './i18n'

/** One choice out of a few, shown as buttons but built from radio inputs. */
function Choice<T extends string | number>({ legend, name, value, options, onChange }: {
  legend: string; name: string; value: T; options: [T, ReactNode][]; onChange(value: T): void
}) {
  return (
    <fieldset>
      <legend>{legend}</legend>
      <div className="choices">
        {options.map(([key, text]) => (
          <label key={key}>
            <input type="radio" name={name} checked={value === key} onChange={() => onChange(key)} />{text}
          </label>
        ))}
      </div>
    </fieldset>
  )
}

/** The list starts with the most played games; the rest are shown on request, so a phone does not scroll forever. */
const POPULAR = 12

export function AdvisorForm() {
  const { t, money } = useI18n()
  const navigate = useNavigate()
  const [ask, setAsk] = useState(lastAsk)
  const [budget, setBudget] = useState(String(ask.budget))
  const [wrong, setWrong] = useState(false)
  const [games, setGames] = useState<Game[]>([])
  const [allGames, setAllGames] = useState(false)
  // Without the list the form still works, only without a choice of games
  useEffect(() => {
    api<Game[]>('GET', '/games').then(list => {
      setGames(list)
      // A remembered game may have been removed since; it could not be unticked and the search would fail
      setAsk(a => ({ ...a, games: a.games.filter(id => list.some(g => g.id === id)) }))
    }, () => {})
  }, [])

  const amount = Number(budget)
  const valid = Number.isInteger(amount) && amount >= MIN_BUDGET && amount <= MAX_BUDGET

  function submit(e: FormEvent) {
    e.preventDefault()
    setWrong(!valid)
    if (!valid) return document.getElementById('budget')?.focus()
    const asked = { ...ask, budget: amount }
    rememberAsk(asked)
    navigate(`/results?${toQuery(asked)}`)
  }

  const toggle = (id: string) => setAsk(a => ({
    ...a, games: a.games.includes(id) ? a.games.filter(g => g !== id) : [...a.games, id],
  }))

  return (
    <form className="advisor" onSubmit={submit} noValidate aria-label={t('advisor.form')}>
      <div className="advisor-top">
        <div>
          <label htmlFor="budget">{t('advisor.budget')}</label>
          <div className="budget">
            <input id="budget" inputMode="numeric" autoComplete="off" maxLength={5} value={budget}
              aria-invalid={wrong && !valid} aria-describedby="budget-error"
              onChange={e => setBudget(e.target.value.replace(/\D/g, ''))} />
            <span aria-hidden="true">€</span>
          </div>
          <input type="range" min={450} max={4000} step={50} value={amount || 450} aria-label={t('advisor.slider')}
            aria-valuetext={money(amount)} onChange={e => setBudget(e.target.value)} />
          <span id="budget-error" className="field-error" role="alert">
            {wrong && !valid && t('advisor.budgetWrong', { min: money(MIN_BUDGET), max: money(MAX_BUDGET) })}
          </span>
        </div>
        <Choice legend={t('advisor.use')} name="use" value={ask.use} onChange={use => setAsk({ ...ask, use })}
          options={USES.map(use => [use, t(`use.${use}`)])} />
        {playsGames(ask.use) && (
          <Choice legend={t('perf.resolution')} name="resolution" value={ask.resolution} options={RESOLUTIONS}
            onChange={resolution => setAsk({ ...ask, resolution })} />
        )}
      </div>

      {playsGames(ask.use) && games.length > 0 && (
        <fieldset>
          <legend>{t('advisor.games')} <span>{t('advisor.gamesHint', { max: MAX_GAMES, count: ask.games.length })}</span></legend>
          <div className="game-picks">
            {games.filter((game, i) => allGames || i < POPULAR || ask.games.includes(game.id)).map(game => {
              const on = ask.games.includes(game.id)
              return (
                <label key={game.id}>
                  <input type="checkbox" checked={on} disabled={!on && ask.games.length >= MAX_GAMES} onChange={() => toggle(game.id)} />
                  {game.name}
                </label>
              )
            })}
          </div>
          {games.length > POPULAR && (
            <button type="button" className="link" aria-expanded={allGames} onClick={() => setAllGames(all => !all)}>
              {t(allGames ? 'advisor.gamesLess' : 'advisor.gamesAll', { count: games.length })}
            </button>
          )}
        </fieldset>
      )}

      <div className="advisor-end">
        {playsGames(ask.use)
          ? <Choice legend={t('advisor.target')} name="target" value={ask.target} options={TARGETS.map(n => [n, n])}
              onChange={target => setAsk({ ...ask, target })} />
          : <p className="hint">{t(`advisor.about.${ask.use as 'EDITING' | 'OFFICE'}`)}</p>}
        <button className="btn">{t('advisor.submit')}</button>
      </div>
    </form>
  )
}
