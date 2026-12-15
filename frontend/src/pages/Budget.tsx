import { Pencil, Plus, Trash2 } from 'lucide-react'
import { useState } from 'react'
import { Link } from 'react-router-dom'
import { BusyButton, Empty, ErrorNote, Field, Loading, Modal, PageHeader, ProgressBar, Stat, useLoad, useToast } from '../components/ui'
import { api, ApiError, type EventSummary, type TripSummary, type Vendor } from '../lib/api'
import { fmtDate, inr } from '../lib/format'

type VDraft = { id?: number; name: string; category: string; phone: string; email: string; notes: string }

export function BudgetPage() {
  const toast = useToast()
  const trips = useLoad(() => api.get<TripSummary[]>('/trips'), [])
  const events = useLoad(() => api.get<EventSummary[]>('/events'), [])
  const vendors = useLoad(() => api.get<Vendor[]>('/vendors'), [])
  const [draft, setDraft] = useState<VDraft | null>(null)
  const [errors, setErrors] = useState<Record<string, string>>({})

  if ((trips.loading && !trips.data) || (events.loading && !events.data)) return <Loading />
  if (trips.error || !trips.data) return <ErrorNote message={trips.error ?? 'Could not load budgets.'} onRetry={trips.reload} />

  const rows = [
    ...trips.data.map((t) => ({ key: `t${t.id}`, to: `/trips/${t.id}?tab=budget`, kind: 'Trip', name: t.name, date: t.departureDate, budget: t.budget, planned: t.plannedTotal, actual: t.actualTotal as number | null })),
    ...(events.data ?? []).map((e) => ({ key: `e${e.id}`, to: `/events/${e.id}?tab=budget`, kind: 'Event', name: e.name, date: e.eventDate, budget: e.budget ?? 0, planned: e.plannedTotal, actual: null as number | null })),
  ].sort((a, b) => b.date.localeCompare(a.date))
  const sum = (f: (r: (typeof rows)[number]) => number) => rows.reduce((n, r) => n + f(r), 0)
  const over = rows.filter((r) => r.budget > 0 && r.planned > r.budget).length

  async function saveVendor() {
    const d = draft!
    if (!d.name.trim()) { setErrors({ name: 'Enter the vendor name.' }); return }
    try {
      const body = { ...d, name: d.name.trim(), email: d.email.trim() || null }
      await (d.id ? api.put(`/vendors/${d.id}`, body) : api.post('/vendors', body))
      setDraft(null); toast.ok('Vendor saved'); await vendors.reload()
    } catch (e) { if (e instanceof ApiError && e.fields) setErrors(e.fields); toast.error(e) }
  }
  async function removeVendor(v: Vendor) {
    if (!confirm(`Delete vendor "${v.name}"? Expense lines linked to this vendor are kept without the link.`)) return
    try { await api.del(`/vendors/${v.id}`); toast.ok('Vendor deleted'); await vendors.reload() } catch (e) { toast.error(e) }
  }
  const set = (p: Partial<VDraft>) => { setDraft((d) => ({ ...d!, ...p })); setErrors({}) }

  return (
    <>
      <PageHeader title="Budget & Expenses" subtitle="Estimated cost against budget for every trip and event. Open one to edit its cost lines." />
      {rows.length === 0 ? <Empty title="Nothing to cost yet" action={<Link to="/trips/new" className="btn btn-accent">Create trip</Link>}>Budgets appear here once you create a trip or an event.</Empty> : (
        <div className="space-y-5">
          <div className="grid grid-cols-2 gap-3 lg:grid-cols-4">
            <Stat label="Total budget set" value={inr(sum((r) => r.budget))} />
            <Stat label="Total estimated cost" value={inr(sum((r) => r.planned))} />
            <Stat label="Actual spend recorded" value={inr(sum((r) => r.actual ?? 0))} hint="Trips only" />
            <Stat label="Over budget" value={over} tone={over > 0 ? 'danger' : 'ok'} hint={over === 1 ? 'plan' : 'plans'} />
          </div>
          <div className="card overflow-x-auto">
            <table className="table min-w-[680px]">
              <thead><tr><th>Plan</th><th className="num">Budget</th><th className="num">Estimated</th><th className="num">Actual</th><th className="w-[200px]">Budget used</th></tr></thead>
              <tbody>
                {rows.map((r) => {
                  const pct = r.budget > 0 ? (r.planned / r.budget) * 100 : null
                  return (
                    <tr key={r.key}>
                      <td><Link to={r.to} className="font-semibold text-brand underline">{r.name}</Link><span className="block text-sm text-muted">{r.kind}, {fmtDate(r.date)}</span></td>
                      <td className="num">{r.budget > 0 ? inr(r.budget) : 'Not set'}</td>
                      <td className={`num ${pct != null && pct > 100 ? 'font-semibold text-danger' : ''}`}>{r.planned > 0 ? inr(r.planned) : 'Not costed'}</td>
                      <td className="num">{r.actual ? inr(r.actual) : '—'}</td>
                      <td>{pct == null ? <span className="text-sm text-muted">No budget set</span> : (
                        <><ProgressBar percent={pct} tone={pct > 100 ? 'danger' : 'brand'} /><span className={`text-sm tabular-nums ${pct > 100 ? 'text-danger' : 'text-muted'}`}>{Math.round(pct)}%{pct > 100 ? `, over by ${inr(r.planned - r.budget)}` : ''}</span></>
                      )}</td>
                    </tr>
                  )
                })}
              </tbody>
            </table>
          </div>
        </div>
      )}

      <section className="mt-8">
        <div className="mb-3 flex flex-wrap items-end justify-between gap-2">
          <div><h2 className="text-2xl">Vendors</h2><p className="text-muted">Operators and suppliers you get quotations from. Link them to cost lines in any budget.</p></div>
          <button className="btn btn-primary" onClick={() => { setErrors({}); setDraft({ name: '', category: '', phone: '', email: '', notes: '' }) }}><Plus size={16} /> Add vendor</button>
        </div>
        {vendors.error ? <ErrorNote message={vendors.error} onRetry={vendors.reload} /> : !vendors.data || vendors.data.length === 0 ? <Empty title="No vendors yet">Add the bus operator, caterer or hotel you are getting quotations from.</Empty> : (
          <div className="grid gap-3 md:grid-cols-2 xl:grid-cols-3">
            {vendors.data.map((v) => (
              <article key={v.id} className="card p-4">
                <div className="flex items-start justify-between gap-2">
                  <div className="min-w-0"><h3 className="truncate font-sans text-lg font-semibold">{v.name}</h3>{v.category && <p className="text-sm text-muted">{v.category}</p>}</div>
                  <div className="flex gap-1">
                    <button className="btn btn-quiet btn-sm" aria-label={`Edit ${v.name}`} onClick={() => { setErrors({}); setDraft({ id: v.id, name: v.name, category: v.category ?? '', phone: v.phone ?? '', email: v.email ?? '', notes: v.notes ?? '' }) }}><Pencil size={14} /></button>
                    <button className="btn btn-quiet btn-sm" aria-label={`Delete ${v.name}`} onClick={() => removeVendor(v)}><Trash2 size={14} /></button>
                  </div>
                </div>
                <p className="mt-1 text-[15px]">{[v.phone, v.email].filter(Boolean).join(', ') || <span className="text-muted">No contact saved</span>}</p>
                {v.notes && <p className="mt-1 text-sm text-muted">{v.notes}</p>}
              </article>
            ))}
          </div>
        )}
      </section>

      {draft && (
        <Modal title={draft.id ? 'Edit vendor' : 'Add vendor'} onClose={() => setDraft(null)}>
          <div className="grid gap-3 sm:grid-cols-2">
            <Field label="Name" error={errors.name} className="sm:col-span-2"><input className="input" value={draft.name} onChange={(e) => set({ name: e.target.value })} autoFocus /></Field>
            <Field label="Category" hint="Transport, catering, hotel"><input className="input" value={draft.category} onChange={(e) => set({ category: e.target.value })} /></Field>
            <Field label="Phone" error={errors.phone}><input className="input" type="tel" value={draft.phone} onChange={(e) => set({ phone: e.target.value })} /></Field>
            <Field label="Email" error={errors.email} className="sm:col-span-2"><input className="input" type="email" value={draft.email} onChange={(e) => set({ email: e.target.value })} /></Field>
            <Field label="Notes" className="sm:col-span-2"><textarea className="input" rows={2} value={draft.notes} onChange={(e) => set({ notes: e.target.value })} /></Field>
          </div>
          <div className="mt-4 flex justify-end gap-2"><button className="btn" onClick={() => setDraft(null)}>Cancel</button><BusyButton className="btn btn-primary" onClick={saveVendor}>Save vendor</BusyButton></div>
        </Modal>
      )}
    </>
  )
}
