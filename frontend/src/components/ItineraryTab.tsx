import { AlertTriangle, BedDouble, Copy, Pencil, Plus, RefreshCw, Trash2, Utensils } from 'lucide-react'
import { useState } from 'react'
import { api, type Activity, type Trip, type TripDay } from '../lib/api'
import { fmtDate, itineraryText, label, minutes, whatsappUrl } from '../lib/format'
import { ACTIVITY_TYPES, TIMES_OF_DAY } from '../lib/options'
import { BusyButton, Empty, Select, useToast } from './ui'

const DOT: Record<string, string> = { TRAVEL: '›', MEAL: '•', REST: '•', CHECK_IN: '⌂', CHECK_OUT: '⌂' }

export function ItineraryTab({ trip, onSaved, onRegenerate, busy }: { trip: Trip; onSaved: (t: Trip) => void; onRegenerate: () => void; busy: boolean }) {
  const toast = useToast()
  const [draft, setDraft] = useState<TripDay[] | null>(null)

  if (trip.days.length === 0) {
    return <Empty title="No itinerary yet" action={<button className="btn btn-accent" disabled={busy} onClick={onRegenerate}>Generate itinerary</button>}>Generate a day-by-day plan, then edit anything that does not suit the group.</Empty>
  }

  if (draft) {
    const setDay = (i: number, patch: Partial<TripDay>) => setDraft(draft.map((d, n) => (n === i ? { ...d, ...patch } : d)))
    const setAct = (i: number, j: number, patch: Partial<Activity>) => setDay(i, { activities: draft[i].activities.map((a, n) => (n === j ? { ...a, ...patch } : a)) })
    const save = async () => {
      if (draft.some((d) => d.activities.some((a) => !a.title.trim()))) { toast.error('Every activity needs a title.'); return }
      try {
        const body = { days: draft.map((d) => ({
          title: d.title ?? '', location: d.location ?? '', mealSuggestions: d.mealSuggestions ?? '', accommodationSuggestion: d.accommodationSuggestion ?? '', travelNotes: d.travelNotes ?? '',
          activities: d.activities.map((a) => ({
            timeOfDay: a.timeOfDay, startTime: a.startTime ?? '', durationMinutes: Number(a.durationMinutes) || 0, title: a.title.trim(), description: a.description ?? '',
            type: a.type, travelTimeFromPrevious: a.travelTimeFromPrevious ?? '', needsConfirmation: a.needsConfirmation, confirmationNote: a.confirmationNote ?? '',
          })),
        })) }
        onSaved(await api.put<Trip>(`/trips/${trip.id}/itinerary`, body))
        setDraft(null)
        toast.ok('Itinerary saved')
      } catch (e) { toast.error(e) }
    }
    return (
      <div className="space-y-5">
        <div className="sticky top-0 z-10 -mx-4 flex flex-wrap items-center justify-between gap-2 border-b border-line bg-bg px-4 py-2 md:mx-0 md:px-0">
          <p className="font-semibold">Editing itinerary</p>
          <div className="flex gap-2">
            <button className="btn" onClick={() => setDraft(null)}>Discard changes</button>
            <BusyButton className="btn btn-primary" onClick={save}>Save itinerary</BusyButton>
          </div>
        </div>
        {draft.map((d, i) => (
          <section key={i} className="card space-y-3 p-4">
            <h3 className="text-xl">Day {d.dayNumber}{d.date ? `, ${fmtDate(d.date, false)}` : ''}</h3>
            <div className="grid gap-3 sm:grid-cols-2">
              <label><span className="label">Day title</span><input className="input" value={d.title ?? ''} onChange={(e) => setDay(i, { title: e.target.value })} /></label>
              <label><span className="label">Location</span><input className="input" value={d.location ?? ''} onChange={(e) => setDay(i, { location: e.target.value })} /></label>
            </div>
            <div className="space-y-2">
              {d.activities.map((a, j) => (
                <div key={j} className="rounded-md border border-line bg-sunken p-3">
                  <div className="grid grid-cols-2 gap-2 sm:grid-cols-[130px_100px_100px_1fr_auto]">
                    <Select className="input input-sm" aria-label="Part of day" value={a.timeOfDay} onChange={(v) => setAct(i, j, { timeOfDay: v as Activity['timeOfDay'] })} options={TIMES_OF_DAY} />
                    <input className="input input-sm" aria-label="Start time" placeholder="09:00" value={a.startTime ?? ''} onChange={(e) => setAct(i, j, { startTime: e.target.value })} />
                    <input className="input input-sm" aria-label="Duration in minutes" type="number" min={0} placeholder="min" value={a.durationMinutes || ''} onChange={(e) => setAct(i, j, { durationMinutes: Number(e.target.value) })} />
                    <Select className="input input-sm" aria-label="Activity type" value={a.type} onChange={(v) => setAct(i, j, { type: v })} options={ACTIVITY_TYPES} />
                    <button className="btn btn-danger btn-sm col-span-2 sm:col-span-1" onClick={() => setDay(i, { activities: d.activities.filter((_, n) => n !== j) })} aria-label="Remove activity"><Trash2 size={14} /></button>
                  </div>
                  <input className="input input-sm mt-2" aria-label="Activity title" placeholder="Activity title" value={a.title} onChange={(e) => setAct(i, j, { title: e.target.value })} />
                  <textarea className="input input-sm mt-2" aria-label="Description" rows={2} placeholder="Description" value={a.description ?? ''} onChange={(e) => setAct(i, j, { description: e.target.value })} />
                  <div className="mt-2 flex flex-wrap items-center gap-3">
                    <label className="inline-flex items-center gap-2 text-[15px]"><input type="checkbox" checked={a.needsConfirmation} onChange={(e) => setAct(i, j, { needsConfirmation: e.target.checked })} /> Needs confirmation</label>
                    {a.needsConfirmation && <input className="input input-sm min-w-0 flex-1" aria-label="What to confirm" placeholder="What needs confirming" value={a.confirmationNote ?? ''} onChange={(e) => setAct(i, j, { confirmationNote: e.target.value })} />}
                  </div>
                </div>
              ))}
              <button className="btn btn-sm" onClick={() => setDay(i, { activities: [...d.activities, { timeOfDay: 'MORNING', startTime: '', durationMinutes: 60, title: '', type: 'ACTIVITY', needsConfirmation: false }] })}><Plus size={14} /> Add activity</button>
            </div>
            <div className="grid gap-3 sm:grid-cols-3">
              <label><span className="label">Meals</span><textarea className="input" rows={2} value={d.mealSuggestions ?? ''} onChange={(e) => setDay(i, { mealSuggestions: e.target.value })} /></label>
              <label><span className="label">Stay</span><textarea className="input" rows={2} value={d.accommodationSuggestion ?? ''} onChange={(e) => setDay(i, { accommodationSuggestion: e.target.value })} /></label>
              <label><span className="label">Travel notes</span><textarea className="input" rows={2} value={d.travelNotes ?? ''} onChange={(e) => setDay(i, { travelNotes: e.target.value })} /></label>
            </div>
          </section>
        ))}
      </div>
    )
  }

  const text = itineraryText(trip)
  const unconfirmed = trip.days.reduce((n, d) => n + d.activities.filter((a) => a.needsConfirmation).length, 0)

  return (
    <div className="space-y-5">
      <div className="no-print flex flex-wrap gap-2">
        <button className="btn" onClick={() => setDraft(structuredClone(trip.days))}><Pencil size={16} /> Edit itinerary</button>
        <button className="btn" onClick={() => navigator.clipboard.writeText(text).then(() => toast.ok('Itinerary copied'), () => toast.error('Copying is blocked by the browser.'))}><Copy size={16} /> Copy itinerary</button>
        <a className="btn" href={whatsappUrl(text)} target="_blank" rel="noreferrer">Share on WhatsApp</a>
        <button className="btn ml-auto" disabled={busy} onClick={() => { if (confirm('Replace the itinerary with a newly generated one? Your edits to it are lost.')) onRegenerate() }}><RefreshCw size={16} /> Regenerate itinerary</button>
      </div>
      {unconfirmed > 0 && (
        <p className="flex items-start gap-2 rounded-md bg-warn-soft px-3 py-2 text-warn-ink">
          <AlertTriangle size={18} className="mt-0.5 shrink-0" />
          <span>{unconfirmed} item{unconfirmed > 1 ? 's' : ''} need confirmation. Opening hours, darshan timings and travel availability are not verified. Check them with the place or operator.</span>
        </p>
      )}
      {trip.days.map((d) => (
        <section key={d.dayNumber} className="card p-4 md:p-5">
          <header className="mb-4 flex flex-wrap items-baseline gap-x-3 gap-y-1 border-b border-line pb-3">
            <h3 className="text-2xl">Day {d.dayNumber}</h3>
            {d.date && <span className="text-muted">{fmtDate(d.date)}</span>}
            {d.title && <span className="font-semibold">{d.title}</span>}
            {d.location && <span className="ml-auto text-muted">{d.location}</span>}
          </header>
          {TIMES_OF_DAY.map((part) => {
            const acts = d.activities.filter((a) => a.timeOfDay === part)
            if (acts.length === 0) return null
            return (
              <div key={part} className="mb-4">
                <h4 className="mb-2 font-sans text-sm font-semibold text-muted">{label(part)}</h4>
                <ol className="route space-y-3">
                  {acts.map((a, n) => (
                    <li key={a.id ?? n} className="route-stop">
                      <span className="route-dot" data-kind={a.type} data-flag={a.needsConfirmation} aria-hidden>{DOT[a.type] ?? ''}</span>
                      <p className="flex flex-wrap items-baseline gap-x-2">
                        {a.startTime && <span className="font-semibold tabular-nums">{a.startTime}</span>}
                        <span className="font-semibold">{a.title}</span>
                        {a.durationMinutes > 0 && <span className="text-sm text-muted">{minutes(a.durationMinutes)}</span>}
                      </p>
                      {a.travelTimeFromPrevious && <p className="text-sm text-muted">Travel: {a.travelTimeFromPrevious}</p>}
                      {a.description && <p className="max-w-prose text-[15px]">{a.description}</p>}
                      {a.needsConfirmation && <p className="mt-1 inline-flex items-start gap-1.5 rounded bg-warn-soft px-2 py-0.5 text-sm text-warn-ink"><AlertTriangle size={14} className="mt-0.5 shrink-0" /> {a.confirmationNote || 'Needs confirmation'}</p>}
                    </li>
                  ))}
                </ol>
              </div>
            )
          })}
          {(d.mealSuggestions || d.accommodationSuggestion || d.travelNotes) && (
            <div className="grid gap-3 border-t border-line pt-3 text-[15px] md:grid-cols-3">
              {d.mealSuggestions && <p><span className="flex items-center gap-1.5 text-sm font-semibold text-muted"><Utensils size={14} /> Meals</span>{d.mealSuggestions}</p>}
              {d.accommodationSuggestion && <p><span className="flex items-center gap-1.5 text-sm font-semibold text-muted"><BedDouble size={14} /> Stay</span>{d.accommodationSuggestion}</p>}
              {d.travelNotes && <p><span className="block text-sm font-semibold text-muted">Travel notes</span>{d.travelNotes}</p>}
            </div>
          )}
        </section>
      ))}
    </div>
  )
}
