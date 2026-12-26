import { CircleCheck, TriangleAlert, X } from 'lucide-react'
import { useEffect, useState } from 'react'
import { useNavigate } from 'react-router'
import { api, type Message } from '../api'
import { buildRequest, powerDraw, REQUIRED, SLOTS, totalPrice, typeOf, useBuild, type Chosen, type Slot } from '../build'
import { useData } from '../data'
import { useI18n } from '../i18n'
import { SPECS, type Part } from '../parts'
import { Performance } from '../Performance'
import { Suggestions, useSuggestions } from '../Suggestions'
import { Confirm, PageHead, PartFacts, PartImage, Problem, useToast, WithParts } from '../ui'
import { Picker } from './Picker'

export function Configurator() {
  const { t } = useI18n()
  return (
    <main>
      <PageHead title={t('config.title')} lead={t('config.lead')} />
      <div className="wrap band">
        <WithParts>{parts => <Builder parts={parts} />}</WithParts>
      </div>
    </main>
  )
}

function Builder({ parts }: { parts: Part[] }) {
  const { t, money } = useI18n()
  const build = useBuild(parts)
  const { chosen } = build
  const [open, setOpen] = useState<Slot>()

  const boardSlots = Number(chosen.motherboard?.details?.ramSlots ?? 4)
  const visible = SLOTS.filter(slot => {
    if (typeOf(slot) !== 'RAM' || slot === 'ram-0' || chosen[slot]) return true
    return chosen['ram-0'] && Number(slot.slice(4)) < boardSlots
  })

  const label = (slot: Slot) => {
    const type = t(`type.${typeOf(slot)}`)
    return slot.includes('-') ? t('config.slot', { type, number: Number(slot.split('-')[1]) + 1 }) : type
  }

  return (
    <div className="builder">
      <div>
      <ul className="slots">
        {visible.map(slot => {
          const part = chosen[slot]
          const locked = slot === 'ram-0' && !chosen.motherboard && !part
          return (
            <li key={slot}>
              <div className="slot-name">
                {label(slot)}
                {!REQUIRED.includes(slot) && !part && <span>{t('config.optional')}</span>}
              </div>
              {part ? (
                <>
                  <div className="slot-part">
                    <PartImage part={part} />
                    <div><b>{part.name}</b><PartFacts part={part} specs={SPECS[part.type]} /></div>
                  </div>
                  <span className="money">{money(part.price)}</span>
                  <div className="slot-actions">
                    <button className="btn small ghost" onClick={() => setOpen(slot)}
                      aria-label={`${t('config.change')}: ${label(slot)}`}>{t('config.change')}</button>
                    <button className="icon" aria-label={t('config.remove', { part: part.name })}
                      onClick={() => build.choose(slot, undefined)}><X /></button>
                  </div>
                </>
              ) : (
                <button className="btn small choose" disabled={locked} onClick={() => setOpen(slot)}
                  aria-label={locked ? undefined : `${t('config.choose')}: ${label(slot)}`}>
                  {t(locked ? 'config.boardFirst' : 'config.choose')}
                </button>
              )}
            </li>
          )
        })}
      </ul>
      <Performance cpu={chosen.cpu} gpu={chosen.gpu} />
      </div>

      <Summary build={build} label={label} />

      {open && (
        <Picker slot={open} title={t('picker.title', { type: label(open) })} chosen={chosen}
          candidates={parts.filter(p => p.type === typeOf(open))}
          onPick={part => { build.choose(open, part); setOpen(undefined) }}
          onClose={() => setOpen(undefined)} />
      )}
    </div>
  )
}

type Check = 'waiting' | 'failed' | Message[]

/** Asks the server about the whole build after every change. */
function useCheck(chosen: Chosen): Check {
  const [check, setCheck] = useState<Check>('waiting')
  const request = JSON.stringify(buildRequest(chosen, ''))
  const empty = Object.keys(chosen).length === 0
  useEffect(() => {
    if (empty) return
    let current = true
    setCheck('waiting')
    api<{ errors: Message[] }>('POST', '/builds/check-compatibility', JSON.parse(request))
      .then(r => { if (current) setCheck(r.errors) }, () => { if (current) setCheck('failed') })
    return () => { current = false }
  }, [request, empty])
  return check
}

function Summary({ build, label }: { build: ReturnType<typeof useBuild>; label(slot: Slot): string }) {
  const { t, money, message } = useI18n()
  const { user, setUser } = useData()
  const { chosen } = build
  const check = useCheck(chosen)
  const suggestions = useSuggestions(chosen)
  const toast = useToast()
  const navigate = useNavigate()
  const [saving, setSaving] = useState(false)
  const [error, setError] = useState<unknown>()
  const [clearing, setClearing] = useState(false)
  useEffect(() => { setError(undefined) }, [chosen, build.name])

  const empty = Object.keys(chosen).length === 0
  const missing = REQUIRED.filter(slot => !chosen[slot])
  const broken = Array.isArray(check) && check.length > 0
  // Without a graphics card a finished build may have a problem that shows only here
  const fixing = broken || (Array.isArray(suggestions.found) && suggestions.found.some(s => s.solves.length > 0))
  const advice = check !== 'waiting' && <Suggestions suggestions={suggestions} fixing={fixing} chosen={chosen} onApply={build.replace} />
  const draw = powerDraw(chosen)
  const wattage = Number(chosen.psu?.details?.wattage ?? 0)
  const name = build.name ?? t('config.defaultName')

  async function save() {
    if (!user) return navigate('/login?next=/configurator')
    setSaving(true)
    setError(undefined)
    try {
      await api('POST', '/builds', buildRequest(chosen, name.trim()))
      toast(t('config.saved'))
      navigate('/builds')
    } catch (e) {
      if ((e as { status?: number }).status === 401) setUser(null)
      setError(e)
    } finally {
      setSaving(false)
    }
  }

  return (
    <aside className="summary" aria-label={t('config.summary')}>
      <div className="total"><span>{t('config.total')}</span><b>{money(totalPrice(chosen))}</b></div>

      <div className="power">
        <div>
          <span>{t('config.power')}</span>
          <b>{wattage ? t('config.powerOf', { draw, wattage }) : t('config.powerOnly', { draw })}</b>
        </div>
        {wattage > 0 && (
          <div className="bar"><i className={draw > wattage ? 'over' : ''} style={{ width: `${Math.min(100, (draw / wattage) * 100)}%` }} /></div>
        )}
      </div>

      <div className="check" aria-live="polite">
        {empty ? <p>{t('config.empty')}</p>
          : check === 'waiting' ? <p>{t('common.loading')}</p>
          : check === 'failed' ? <p>{t('config.checkFailed')}</p>
          : check.length === 0 ? <p className="ok"><CircleCheck />{t('config.fits')}</p>
          : (
            <div className="notice bad">
              <p><TriangleAlert /><b>{t('config.problems')}</b></p>
              <ul>{[...new Set(check.map(message))].map(text => <li key={text}>{text}</li>)}</ul>
            </div>
          )}
      </div>

      {fixing && advice}

      {!empty && (
        <>
          <label className="field">
            {t('config.name')}
            <input value={name} maxLength={100} onChange={e => build.setName(e.target.value)} />
          </label>
          {missing.length > 0 && <p className="hint">{t('config.missing', { parts: missing.map(label).join(', ') })}</p>}
          {error !== undefined && <Problem error={error} />}
          <button className="btn" onClick={save}
            disabled={saving || missing.length > 0 || !name.trim() || broken}>
            {t(user ? 'config.save' : 'config.saveLogin')}
          </button>
          <button className="link" onClick={() => setClearing(true)}>{t('config.clear')}</button>
        </>
      )}
      {!fixing && advice}
      {clearing && (
        <Confirm text={t('config.clearAsk')} yes={t('config.clearYes')} onClose={() => setClearing(false)}
          onYes={() => { build.clear(); setClearing(false) }} />
      )}
    </aside>
  )
}
