import { Loader2, Plus, Trash2 } from 'lucide-react'
import { useEffect, useState } from 'react'
import { Link, useNavigate, useSearchParams } from 'react-router-dom'
import { BusyButton, Empty, ErrorNote, Field, Loading, Modal, PageHeader, Select, StatusTag, Toggle, useLoad, useToast } from '../components/ui'
import { api, ApiError, type EventSummary, type PlannerEvent, type Templates } from '../lib/api'
import { addDays, fmtDate, inr, label, numOrNull } from '../lib/format'
import { EVENT_TYPES } from '../lib/options'

export type EventForm = { name: string; eventType: string; eventDate: string; startTime: string; venue: string; attendees: string; durationHours: string; budget: string; notes: string; branded: boolean }

const blank = (): EventForm => ({
  name: '', eventType: 'SPIRITUAL_GATHERING', eventDate: addDays(new Date().toISOString().slice(0, 10), 21), startTime: '17:00', venue: '', attendees: '100',
  durationHours: '4', budget: '', notes: '', branded: true,
})

export const eventBody = (f: EventForm) => ({
  ...f, name: f.name.trim(), venue: f.venue.trim(), attendees: Number(f.attendees) || 0, durationHours: Number(f.durationHours) || 0, budget: numOrNull(f.budget), notes: f.notes || null,
})

export function validateEvent(f: EventForm) {
  const e: Record<string, string> = {}
  if (!f.name.trim()) e.name = 'Give the event a name.'
  if (!f.eventDate) e.eventDate = 'Choose the event date.'
  if (!f.venue.trim()) e.venue = 'Enter the venue.'
  if ((Number(f.attendees) || 0) < 1) e.attendees = 'At least one attendee is needed.'
  const h = Number(f.durationHours)
  if (!(h >= 0.5 && h <= 72)) e.durationHours = 'Enter a duration between 0.5 and 72 hours.'
  return e
}

export function EventFields({ form, set, errors }: { form: EventForm; set: (p: Partial<EventForm>) => void; errors: Record<string, string> }) {
  return (
    <div className="grid gap-3 sm:grid-cols-2">
      <Field label="Event name" error={errors.name} className="sm:col-span-2"><input className="input" value={form.name} onChange={(e) => set({ name: e.target.value })} placeholder="Janmashtami Celebration" /></Field>
      <Field label="Event type"><Select value={form.eventType} onChange={(v) => set({ eventType: v })} options={EVENT_TYPES} /></Field>
      <Field label="Venue" error={errors.venue}><input className="input" value={form.venue} onChange={(e) => set({ venue: e.target.value })} /></Field>
      <Field label="Date" error={errors.eventDate}><input className="input" type="date" value={form.eventDate} onChange={(e) => set({ eventDate: e.target.value })} /></Field>
      <Field label="Start time" error={errors.startTime}><input className="input" type="time" value={form.startTime} onChange={(e) => set({ startTime: e.target.value })} /></Field>
      <Field label="Number of attendees" error={errors.attendees}><input className="input" type="number" min={1} value={form.attendees} onChange={(e) => set({ attendees: e.target.value })} /></Field>
      <Field label="Duration (hours)" error={errors.durationHours}><input className="input" type="number" min={0.5} step={0.5} value={form.durationHours} onChange={(e) => set({ durationHours: e.target.value })} /></Field>
      <Field label="Budget (₹)" error={errors.budget} hint="Optional."><input className="input" type="number" min={0} value={form.budget} onChange={(e) => set({ budget: e.target.value })} /></Field>
      <div className="flex items-end pb-2"><Toggle checked={form.branded} onChange={(v) => set({ branded: v })}>Business branding</Toggle></div>
      <Field label="Notes for the plan" className="sm:col-span-2" hint="Programme items that must be included, guests, restrictions.">
        <textarea className="input" rows={3} maxLength={2000} value={form.notes} onChange={(e) => set({ notes: e.target.value })} />
      </Field>
    </div>
  )
}

export function EventsPage() {
  const toast = useToast()
  const navigate = useNavigate()
  const [params, setParams] = useSearchParams()
  const { data, error, loading, reload } = useLoad(() => api.get<EventSummary[]>('/events'), [])
  const [form, setForm] = useState<EventForm | null>(null)
  const [errors, setErrors] = useState<Record<string, string>>({})
  const [phase, setPhase] = useState<null | 'saving' | 'generating'>(null)

  useEffect(() => {
    const tid = params.get('template')
    if (!tid) return
    api.get<Templates>('/templates').then((all) => {
      const tpl = all.events.find((t) => t.id === tid)
      const v = tpl?.values ?? {}
      setForm({ ...blank(), name: tpl?.name ?? '', eventType: v.eventType ?? 'SPIRITUAL_GATHERING', attendees: String(v.attendees ?? 100), durationHours: String(v.durationHours ?? 4), startTime: v.startTime ?? '17:00' })
    }).catch(() => setForm(blank()))
    setParams({}, { replace: true })
  }, []) // eslint-disable-line react-hooks/exhaustive-deps

  async function create(generate: boolean) {
    const found = validateEvent(form!)
    setErrors(found)
    if (Object.keys(found).length) return
    setPhase('saving')
    try {
      const ev = await api.post<PlannerEvent>('/events', eventBody(form!))
      if (generate) {
        setPhase('generating')
        try { await api.post(`/events/${ev.id}/generate`) } catch (e) { toast.error(e) }
      }
      toast.ok('Event created')
      navigate(`/events/${ev.id}`)
    } catch (e) {
      if (e instanceof ApiError && e.fields) setErrors(e.fields)
      toast.error(e)
      setPhase(null)
    }
  }
  async function remove(ev: EventSummary) {
    if (!confirm(`Delete "${ev.name}"? Its schedule, budget and checklist are deleted too. This cannot be undone.`)) return
    try { await api.del(`/events/${ev.id}`); toast.ok('Event deleted'); await reload() } catch (e) { toast.error(e) }
  }

  if (loading && !data) return <Loading />
  if (error || !data) return <ErrorNote message={error ?? 'Could not load events.'} onRetry={reload} />
  const open = () => { setErrors({}); setForm(blank()) }

  return (
    <>
      <PageHeader title="Event Planner" subtitle="Schedules, budgets, checklists and invitations for gatherings."
        actions={<button className="btn btn-accent" onClick={open}><Plus size={16} /> Plan an event</button>} />
      {data.length === 0 ? (
        <Empty title="No events yet" action={<><button className="btn btn-accent" onClick={open}>Plan an event</button><Link className="btn" to="/templates">Start from a template</Link></>}>
          Plan a satsang, seminar, festival or family celebration with a schedule, a budget and a task checklist.
        </Empty>
      ) : (
        <div className="grid gap-3 md:grid-cols-2">
          {data.map((ev) => {
            const over = ev.budget != null && ev.budget > 0 && ev.plannedTotal > ev.budget
            return (
              <article key={ev.id} className="card flex flex-col p-4">
                <div className="flex items-start justify-between gap-3">
                  <Link to={`/events/${ev.id}`} className="min-w-0 hover:underline"><h2 className="truncate font-sans text-xl font-semibold">{ev.name}</h2></Link>
                  <StatusTag value={ev.status} />
                </div>
                <p className="text-muted">{label(ev.eventType)} at {ev.venue}</p>
                <p className="mt-2">{fmtDate(ev.eventDate)}{ev.startTime ? `, ${ev.startTime}` : ''}, {ev.attendees} attendees</p>
                <p className="mt-1">
                  {ev.generated ? <>Estimated <strong className={over ? 'text-danger' : ''}>{inr(ev.plannedTotal)}</strong></> : <span className="text-muted">Plan not generated yet</span>}
                  {ev.budget != null && ev.budget > 0 && <span className="text-muted"> of {inr(ev.budget)} budget{over ? ' (over)' : ''}</span>}
                </p>
                <div className="mt-3 flex gap-1.5 border-t border-line pt-3">
                  <Link to={`/events/${ev.id}`} className="btn btn-primary btn-sm">Open</Link>
                  <BusyButton className="btn btn-danger btn-sm ml-auto" onClick={() => remove(ev)}><Trash2 size={14} /> Delete</BusyButton>
                </div>
              </article>
            )
          })}
        </div>
      )}

      {form && (
        <Modal title="Plan an event" onClose={() => { if (!phase) setForm(null) }} wide>
          {phase === 'generating' ? (
            <div className="py-10 text-center" role="status"><Loader2 className="mx-auto animate-spin text-brand" size={32} /><p className="mt-3 text-muted">Preparing the schedule, budget and checklist.</p></div>
          ) : (
            <>
              <EventFields form={form} set={(p) => { setForm({ ...form, ...p }); setErrors({}) }} errors={errors} />
              <div className="mt-4 flex flex-wrap justify-end gap-2">
                <button className="btn" disabled={phase != null} onClick={() => create(false)}>Save without generating</button>
                <button className="btn btn-accent" disabled={phase != null} onClick={() => create(true)}>{phase === 'saving' && <Loader2 className="animate-spin" size={16} />} Create event and generate plan</button>
              </div>
            </>
          )}
        </Modal>
      )}
    </>
  )
}
