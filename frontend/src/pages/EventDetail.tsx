import { AlertTriangle, Download, Pencil, Plus, RefreshCw, Sparkles, Trash2 } from 'lucide-react'
import { useState } from 'react'
import { useParams, useSearchParams } from 'react-router-dom'
import { BudgetPanel } from '../components/BudgetPanel'
import { InvitationPanel } from '../components/InvitationPanel'
import { BusyButton, Empty, ErrorNote, Loading, Modal, PageHeader, ProgressBar, Select, StatusTag, Tabs, useLoad, useToast } from '../components/ui'
import { api, ApiError, eventRequest, type EventTask, type PlannerEvent, type ScheduleItem } from '../lib/api'
import { fmtDate, inr, label, minutes, packedPercent } from '../lib/format'
import { EVENT_EXPENSE_CATEGORIES, SPIRITUAL_TYPES, STATUSES } from '../lib/options'
import { EventFields, eventBody, validateEvent, type EventForm } from './Events'

export function EventDetailPage() {
  const { id } = useParams()
  const toast = useToast()
  const [params, setParams] = useSearchParams()
  const tab = params.get('tab') ?? 'schedule'
  const { data: ev, error, loading, reload, set } = useLoad(() => api.get<PlannerEvent>(`/events/${id}`), [id])
  const [version, setVersion] = useState(0)
  const [generating, setGenerating] = useState(false)
  const [form, setForm] = useState<EventForm | null>(null)
  const [errors, setErrors] = useState<Record<string, string>>({})

  if (loading && !ev) return <Loading />
  if (error || !ev) return <ErrorNote message={error ?? 'Could not load this event.'} onRetry={reload} />
  const base = `/events/${ev.id}`
  const update = (e: PlannerEvent) => { set(e); setVersion((v) => v + 1) }

  async function generate() {
    if (ev!.generatedAt && !confirm('Regenerate the plan? The AI-written schedule, estimates and checklist are replaced. Items you added yourself and quotations are kept.')) return
    setGenerating(true)
    try { update(await api.post<PlannerEvent>(`${base}/generate`)); toast.ok('Plan generated') } catch (e) { toast.error(e) } finally { setGenerating(false) }
  }
  async function saveDetails() {
    const found = validateEvent(form!)
    setErrors(found)
    if (Object.keys(found).length) return
    try {
      update(await api.put<PlannerEvent>(base, eventRequest(ev!, eventBody(form!))))
      setForm(null); toast.ok('Event saved')
    } catch (e) { if (e instanceof ApiError && e.fields) setErrors(e.fields); toast.error(e) }
  }
  const dl = (path: string) => api.download(path).catch((e) => toast.error(e))

  return (
    <>
      <PageHeader title={ev.name}
        subtitle={<>{label(ev.eventType)} at {ev.venue}, {fmtDate(ev.eventDate)}{ev.startTime ? `, ${ev.startTime}` : ''}, {ev.attendees} attendees <StatusTag value={ev.status} /></>}
        actions={<>
          <Select className="input w-auto" aria-label="Status" value={ev.status} options={STATUSES}
            onChange={async (v) => { try { update(await api.put<PlannerEvent>(base, eventRequest(ev, { status: v }))); toast.ok('Status updated') } catch (e) { toast.error(e) } }} />
          <button className="btn" onClick={() => { setErrors({}); setForm({ name: ev.name, eventType: ev.eventType, eventDate: ev.eventDate, startTime: ev.startTime ?? '', venue: ev.venue, attendees: String(ev.attendees), durationHours: String(ev.durationHours), budget: ev.budget != null ? String(ev.budget) : '', notes: ev.notes ?? '', branded: ev.branded }) }}><Pencil size={16} /> Edit details</button>
          <button className="btn btn-accent" disabled={generating} onClick={generate}>{generating ? <RefreshCw size={16} className="animate-spin" /> : <Sparkles size={16} />} {ev.generatedAt ? 'Regenerate plan' : 'Generate plan'}</button>
        </>} />

      {ev.aiMode === 'MOCK' && (
        <p className="mb-4 flex items-start gap-2 rounded-md bg-warn-soft px-3 py-2 text-warn-ink">
          <AlertTriangle size={18} className="mt-0.5 shrink-0" />
          <span>This plan was produced in mock development mode from generic rules. Treat the schedule and every amount as a placeholder.</span>
        </p>
      )}

      <Tabs value={tab} onChange={(t) => setParams({ tab: t }, { replace: true })} tabs={[
        { id: 'schedule', label: 'Schedule', count: ev.schedule.length || undefined }, { id: 'budget', label: 'Budget' },
        { id: 'checklist', label: 'Checklist', count: ev.checklist.length || undefined }, { id: 'invitations', label: 'Invitations' }, { id: 'export', label: 'Export' },
      ]} />
      {generating && <Loading text="Preparing the schedule, budget and checklist." />}

      {tab === 'schedule' && <ScheduleTab ev={ev} onSaved={update} onGenerate={generate} busy={generating} />}
      {tab === 'budget' && (
        <BudgetPanel base={base} categories={EVENT_EXPENSE_CATEGORIES} version={version} peopleLabel={`${ev.attendees} attendees`}
          onSettings={async (contingencyPercent, advancePercent) => { set(await api.put<PlannerEvent>(base, eventRequest(ev, { contingencyPercent, advancePercent }))) }}
          exportPath={`${base}/export/budget.pdf`} />
      )}
      {tab === 'checklist' && <ChecklistTab ev={ev} onChange={set} />}
      {tab === 'invitations' && (
        <InvitationPanel base={base} kind="event" spiritual={SPIRITUAL_TYPES.includes(ev.eventType)} branded={ev.branded} languages={['ENGLISH', 'HINDI']}
          defaults={{ pricePerPerson: null, meetingPoint: ev.venue }} invitations={ev.invitations} onChanged={reload} />
      )}
      {tab === 'export' && (
        <div className="grid gap-3 md:grid-cols-2">
          {[{ type: 'schedule', title: 'Event Schedule', ready: ev.schedule.length > 0 }, { type: 'budget', title: 'Event Budget', ready: ev.expenses.length > 0 }].map((d) => (
            <div key={d.type} className="card flex items-center gap-4 p-4">
              <div className="min-w-0 flex-1"><h3 className="font-sans text-lg font-semibold">{d.title}</h3><p className="text-[15px] text-muted">{d.ready ? 'Download as a PDF.' : 'Nothing to export yet.'}</p></div>
              <BusyButton className="btn btn-primary" disabled={!d.ready} onClick={() => dl(`${base}/export/${d.type}.pdf`)}><Download size={16} /> PDF</BusyButton>
            </div>
          ))}
        </div>
      )}

      {form && (
        <Modal title="Edit event details" onClose={() => setForm(null)} wide>
          <EventFields form={form} set={(p) => { setForm({ ...form, ...p }); setErrors({}) }} errors={errors} />
          <div className="mt-4 flex justify-end gap-2"><button className="btn" onClick={() => setForm(null)}>Cancel</button><BusyButton className="btn btn-primary" onClick={saveDetails}>Save event</BusyButton></div>
        </Modal>
      )}
    </>
  )
}

function ScheduleTab({ ev, onSaved, onGenerate, busy }: { ev: PlannerEvent; onSaved: (e: PlannerEvent) => void; onGenerate: () => void; busy: boolean }) {
  const toast = useToast()
  const [draft, setDraft] = useState<ScheduleItem[] | null>(null)

  if (draft) {
    const setItem = (i: number, p: Partial<ScheduleItem>) => setDraft(draft.map((x, n) => (n === i ? { ...x, ...p } : x)))
    const save = async () => {
      if (draft.some((x) => !x.title.trim())) { toast.error('Every schedule item needs a title.'); return }
      try {
        onSaved(await api.put<PlannerEvent>(`/events/${ev.id}/schedule`, { items: draft.map((x) => ({ startTime: x.startTime ?? '', durationMinutes: Number(x.durationMinutes) || 0, title: x.title.trim(), description: x.description ?? '', segment: x.segment ?? '' })) }))
        setDraft(null); toast.ok('Schedule saved')
      } catch (e) { toast.error(e) }
    }
    return (
      <div className="space-y-3">
        <div className="flex flex-wrap items-center justify-between gap-2">
          <p className="font-semibold">Editing schedule</p>
          <div className="flex gap-2"><button className="btn" onClick={() => setDraft(null)}>Discard changes</button><BusyButton className="btn btn-primary" onClick={save}>Save schedule</BusyButton></div>
        </div>
        {draft.map((x, i) => (
          <div key={i} className="card p-3">
            <div className="grid grid-cols-2 gap-2 sm:grid-cols-[120px_110px_1fr_auto]">
              <input className="input input-sm" type="time" aria-label="Start time" value={x.startTime ?? ''} onChange={(e) => setItem(i, { startTime: e.target.value })} />
              <input className="input input-sm" type="number" min={0} aria-label="Duration in minutes" placeholder="min" value={x.durationMinutes || ''} onChange={(e) => setItem(i, { durationMinutes: Number(e.target.value) })} />
              <input className="input input-sm col-span-2 sm:col-span-1" aria-label="Title" placeholder="Programme item" value={x.title} onChange={(e) => setItem(i, { title: e.target.value })} />
              <button className="btn btn-danger btn-sm col-span-2 sm:col-span-1" onClick={() => setDraft(draft.filter((_, n) => n !== i))} aria-label="Remove item"><Trash2 size={14} /></button>
            </div>
            <textarea className="input input-sm mt-2" rows={2} aria-label="Description" placeholder="Details" value={x.description ?? ''} onChange={(e) => setItem(i, { description: e.target.value })} />
          </div>
        ))}
        <button className="btn" onClick={() => setDraft([...draft, { startTime: '', durationMinutes: 30, title: '', description: '' }])}><Plus size={16} /> Add item</button>
      </div>
    )
  }

  if (ev.schedule.length === 0) {
    return <Empty title="No schedule yet" action={<><button className="btn btn-accent" disabled={busy} onClick={onGenerate}>Generate plan</button><button className="btn" onClick={() => setDraft([{ startTime: ev.startTime ?? '', durationMinutes: 30, title: '', description: '' }])}>Write it yourself</button></>}>
      Generate a suggested programme for {ev.attendees} attendees, or enter your own.
    </Empty>
  }
  return (
    <div className="space-y-4">
      <div className="flex gap-2"><button className="btn" onClick={() => setDraft(structuredClone(ev.schedule))}><Pencil size={16} /> Edit schedule</button></div>
      <section className="card p-4 md:p-5">
        <ol className="route space-y-3">
          {ev.schedule.map((x, n) => (
            <li key={x.id ?? n} className="route-stop">
              <span className="route-dot" aria-hidden />
              <p className="flex flex-wrap items-baseline gap-x-2">
                {x.startTime && <span className="font-semibold tabular-nums">{x.startTime}</span>}
                <span className="font-semibold">{x.title}</span>
                {x.durationMinutes > 0 && <span className="text-sm text-muted">{minutes(x.durationMinutes)}</span>}
              </p>
              {x.description && <p className="max-w-prose text-[15px]">{x.description}</p>}
            </li>
          ))}
        </ol>
      </section>
      {ev.planNotes && <p className="max-w-prose whitespace-pre-line text-[15px] text-muted">{ev.planNotes}</p>}
      {ev.budget != null && ev.budget > 0 && <p className="text-[15px] text-muted">Budget set: {inr(ev.budget)}. See the Budget tab for the estimate against it.</p>}
    </div>
  )
}

function ChecklistTab({ ev, onChange }: { ev: PlannerEvent; onChange: (e: PlannerEvent) => void }) {
  const toast = useToast()
  const base = `/events/${ev.id}/tasks`
  const tasks = ev.checklist
  const setTasks = (checklist: EventTask[]) => onChange({ ...ev, checklist })
  const categories = [...new Set(tasks.map((t) => t.category))]
  const [title, setTitle] = useState('')
  const [category, setCategory] = useState('')
  const percent = packedPercent(tasks.map((t) => ({ packed: t.done })))

  async function toggle(t: EventTask) {
    setTasks(tasks.map((x) => (x.id === t.id ? { ...x, done: !x.done } : x)))
    try { await api.put(`${base}/${t.id}`, { category: t.category, title: t.title, done: !t.done }) } catch (e) { setTasks(tasks); toast.error(e) }
  }
  async function add() {
    if (!title.trim()) return
    try {
      const created = await api.post<EventTask>(base, { category: category.trim() || categories[0] || 'General', title: title.trim(), done: false })
      setTasks([...tasks, created]); setTitle('')
    } catch (e) { toast.error(e) }
  }
  async function remove(t: EventTask) {
    try { await api.del(`${base}/${t.id}`); setTasks(tasks.filter((x) => x.id !== t.id)) } catch (e) { toast.error(e) }
  }

  return (
    <div className="space-y-4">
      <div className="card p-4">
        <div className="mb-2 flex items-baseline justify-between gap-2">
          <p className="text-lg font-semibold">{tasks.length === 0 ? 'No tasks yet' : `${percent}% done`}</p>
          <p className="text-muted tabular-nums">{tasks.filter((t) => t.done).length} of {tasks.length} tasks</p>
        </div>
        <ProgressBar percent={percent} tone={percent === 100 && tasks.length > 0 ? 'ok' : 'brand'} />
      </div>
      <form className="flex flex-wrap gap-2" onSubmit={(e) => { e.preventDefault(); void add() }}>
        <input className="input min-w-0 flex-1 basis-48" placeholder="Add a task" aria-label="Task" value={title} onChange={(e) => setTitle(e.target.value)} maxLength={250} />
        <input className="input w-44" placeholder="Category" aria-label="Category" list="task-categories" value={category} onChange={(e) => setCategory(e.target.value)} maxLength={60} />
        <datalist id="task-categories">{categories.map((c) => <option key={c} value={c} />)}</datalist>
        <button className="btn btn-primary" type="submit" disabled={!title.trim()}><Plus size={16} /> Add task</button>
      </form>
      {tasks.length === 0 ? <Empty title="No checklist yet">Generate the plan for a suggested checklist, or add your own tasks above.</Empty> : (
        <div className="grid gap-4 md:grid-cols-2">
          {categories.map((c) => (
            <section key={c} className="card p-4">
              <h3 className="mb-2 font-sans text-lg font-semibold">{c}</h3>
              <ul className="divide-y divide-line">
                {tasks.filter((t) => t.category === c).map((t) => (
                  <li key={t.id} className="flex items-start gap-3 py-2">
                    <label className="flex min-w-0 flex-1 cursor-pointer items-start gap-3">
                      <input type="checkbox" className="mt-1.5 h-4 w-4 accent-[var(--brand)]" checked={t.done} onChange={() => toggle(t)} />
                      <span className={t.done ? 'text-muted line-through' : ''}>{t.title}</span>
                    </label>
                    <button className="btn btn-quiet btn-sm" onClick={() => remove(t)} aria-label={`Delete ${t.title}`}><Trash2 size={14} /></button>
                  </li>
                ))}
              </ul>
            </section>
          ))}
        </div>
      )}
    </div>
  )
}
