import { Download, IndianRupee, Pencil, Plus, Trash2 } from 'lucide-react'
import { useState } from 'react'
import { api, ApiError, type Participant, type ParticipantStats, type Trip } from '../lib/api'
import { fmtDate, inr, label, numOrNull } from '../lib/format'
import { AGE_GROUPS, PAYMENT_STATUSES } from '../lib/options'
import { BusyButton, Empty, ErrorNote, Field, Loading, Modal, Select, Stat, StatusTag, Toggle, useLoad, useToast } from './ui'

type Draft = { id?: number; name: string; mobile: string; email: string; ageGroup: string; emergencyContact: string; paymentStatus: string; confirmed: boolean; amountDue: string; specialRequirements: string }

const today = () => new Date().toISOString().slice(0, 10)

export function PeopleTab({ trip, onChanged }: { trip: Trip; onChanged: () => Promise<void> }) {
  const toast = useToast()
  const base = `/trips/${trip.id}/participants`
  const { data, error, loading, reload } = useLoad(() => api.get<{ participants: Participant[]; stats: ParticipantStats }>(base), [base])
  const [draft, setDraft] = useState<Draft | null>(null)
  const [errors, setErrors] = useState<Record<string, string>>({})
  const [payFor, setPayFor] = useState<number | null>(null)
  const [pay, setPay] = useState({ amount: '', type: 'PAYMENT', method: '', paidOn: today(), note: '' })

  if (loading && !data) return <Loading />
  if (error || !data) return <ErrorNote message={error ?? 'Could not load participants.'} onRetry={reload} />
  const { participants, stats } = data
  const paying = participants.find((p) => p.id === payFor) ?? null
  const after = async () => { await reload(); await onChanged() }
  const share = trip.perPersonBudget ?? (trip.totalBudget ? Math.round(trip.totalBudget / trip.participants) : null)

  const open = (p?: Participant) => {
    setErrors({})
    setDraft({
      id: p?.id, name: p?.name ?? '', mobile: p?.mobile ?? '', email: p?.email ?? '', ageGroup: p?.ageGroup ?? 'ADULT', emergencyContact: p?.emergencyContact ?? '',
      paymentStatus: p?.paymentStatus ?? 'PENDING', confirmed: p?.confirmed ?? false, amountDue: p ? (p.amountDue != null ? String(p.amountDue) : '') : share != null ? String(share) : '',
      specialRequirements: p?.specialRequirements ?? '',
    })
  }
  async function save() {
    const d = draft!
    if (!d.name.trim()) { setErrors({ name: 'Enter the participant name.' }); return }
    const body = { ...d, name: d.name.trim(), email: d.email.trim() || null, amountDue: numOrNull(d.amountDue) }
    try {
      await (d.id ? api.put(`${base}/${d.id}`, body) : api.post(base, body))
      setDraft(null); toast.ok(d.id ? 'Participant saved' : 'Participant added'); await after()
    } catch (e) { if (e instanceof ApiError && e.fields) setErrors(e.fields); toast.error(e) }
  }
  async function remove(p: Participant) {
    if (!confirm(`Remove ${p.name} from this trip? Their payment records are deleted too.`)) return
    try { await api.del(`${base}/${p.id}`); toast.ok('Participant removed'); await after() } catch (e) { toast.error(e) }
  }
  async function addPayment() {
    const amount = numOrNull(pay.amount)
    if (!amount || amount <= 0) { toast.error('Enter an amount greater than zero.'); return }
    try {
      await api.post(`${base}/${payFor}/payments`, { ...pay, amount })
      setPay({ amount: '', type: 'PAYMENT', method: '', paidOn: today(), note: '' }); toast.ok(pay.type === 'REFUND' ? 'Refund recorded' : 'Payment recorded'); await after()
    } catch (e) { toast.error(e) }
  }
  const set = (p: Partial<Draft>) => setDraft((d) => ({ ...d!, ...p }))

  return (
    <div className="space-y-4">
      <div className="grid grid-cols-2 gap-3 lg:grid-cols-4">
        <Stat label="Registered" value={`${stats.total} of ${trip.participants}`} hint={`${stats.confirmed} confirmed`} />
        <Stat label="Payment pending" value={stats.pending} tone={stats.pending > 0 ? 'danger' : undefined} />
        <Stat label="Collected" value={inr(stats.collected)} hint={`of ${inr(stats.due)} due`} />
        <Stat label="Outstanding" value={inr(stats.outstanding)} tone={stats.outstanding > 0 ? 'danger' : 'ok'} />
      </div>
      <div className="flex flex-wrap gap-2">
        <button className="btn btn-primary" onClick={() => open()}><Plus size={16} /> Add participant</button>
        <BusyButton className="btn ml-auto" disabled={participants.length === 0} onClick={() => api.download(`/trips/${trip.id}/participants.csv`).catch((e) => toast.error(e))}><Download size={16} /> CSV</BusyButton>
        <BusyButton className="btn" disabled={participants.length === 0} onClick={() => api.download(`/trips/${trip.id}/export/participants.pdf`).catch((e) => toast.error(e))}><Download size={16} /> PDF</BusyButton>
      </div>

      {participants.length === 0 ? <Empty title="No participants yet">Add people as they register. Their details are visible only to your account.</Empty> : (
        <div className="card overflow-x-auto">
          <table className="table min-w-[720px]">
            <thead><tr><th>Name</th><th>Contact</th><th>Status</th><th className="num">Due</th><th className="num">Paid</th><th className="num">Balance</th><th><span className="sr-only">Actions</span></th></tr></thead>
            <tbody>
              {participants.map((p) => {
                const balance = (p.amountDue ?? 0) - p.amountPaid
                return (
                  <tr key={p.id}>
                    <td>
                      <span className="font-semibold">{p.name}</span>
                      <span className="block text-sm text-muted">{label(p.ageGroup)}{p.confirmed ? ', confirmed' : ', not confirmed'}</span>
                      {p.specialRequirements && <span className="block text-sm text-muted">{p.specialRequirements}</span>}
                    </td>
                    <td className="text-[15px]">{p.mobile || '—'}{p.email && <span className="block text-sm text-muted">{p.email}</span>}{p.emergencyContact && <span className="block text-sm text-muted">Emergency: {p.emergencyContact}</span>}</td>
                    <td><StatusTag value={p.paymentStatus} /></td>
                    <td className="num">{p.amountDue != null ? inr(p.amountDue) : '—'}</td>
                    <td className="num">{inr(p.amountPaid)}</td>
                    <td className={`num ${balance > 0 ? 'font-semibold text-danger' : ''}`}>{p.amountDue != null ? inr(balance) : '—'}</td>
                    <td>
                      <div className="flex justify-end gap-1">
                        <button className="btn btn-sm" onClick={() => setPayFor(p.id)}><IndianRupee size={14} /> Payments</button>
                        <button className="btn btn-quiet btn-sm" onClick={() => open(p)} aria-label={`Edit ${p.name}`}><Pencil size={14} /></button>
                        <button className="btn btn-quiet btn-sm" onClick={() => remove(p)} aria-label={`Remove ${p.name}`}><Trash2 size={14} /></button>
                      </div>
                    </td>
                  </tr>
                )
              })}
            </tbody>
          </table>
        </div>
      )}

      {draft && (
        <Modal title={draft.id ? 'Edit participant' : 'Add participant'} onClose={() => setDraft(null)}>
          <div className="grid gap-3 sm:grid-cols-2">
            <Field label="Name" error={errors.name} className="sm:col-span-2"><input className="input" value={draft.name} onChange={(e) => set({ name: e.target.value })} autoFocus /></Field>
            <Field label="Mobile number" error={errors.mobile}><input className="input" type="tel" value={draft.mobile} onChange={(e) => set({ mobile: e.target.value })} placeholder="+91 98765 43210" /></Field>
            <Field label="Email" error={errors.email}><input className="input" type="email" value={draft.email} onChange={(e) => set({ email: e.target.value })} /></Field>
            <Field label="Age group"><Select value={draft.ageGroup} onChange={(v) => set({ ageGroup: v })} options={AGE_GROUPS} /></Field>
            <Field label="Emergency contact"><input className="input" value={draft.emergencyContact} onChange={(e) => set({ emergencyContact: e.target.value })} /></Field>
            <Field label="Amount due (₹)" error={errors.amountDue}><input className="input" type="number" min={0} value={draft.amountDue} onChange={(e) => set({ amountDue: e.target.value })} /></Field>
            <Field label="Payment status" hint="Updates by itself when you record payments."><Select value={draft.paymentStatus} onChange={(v) => set({ paymentStatus: v })} options={PAYMENT_STATUSES} /></Field>
            <Field label="Special requirements" className="sm:col-span-2"><input className="input" value={draft.specialRequirements} onChange={(e) => set({ specialRequirements: e.target.value })} placeholder="Wheelchair, diet, medication" /></Field>
            <div className="sm:col-span-2"><Toggle checked={draft.confirmed} onChange={(v) => set({ confirmed: v })}>Participation confirmed</Toggle></div>
          </div>
          <div className="mt-4 flex justify-end gap-2"><button className="btn" onClick={() => setDraft(null)}>Cancel</button><BusyButton className="btn btn-primary" onClick={save}>{draft.id ? 'Save participant' : 'Add participant'}</BusyButton></div>
        </Modal>
      )}

      {paying && (
        <Modal title={`Payments: ${paying.name}`} onClose={() => setPayFor(null)}>
          <p className="mb-3 flex flex-wrap items-center gap-2">Paid <strong>{inr(paying.amountPaid)}</strong>{paying.amountDue != null && <>of {inr(paying.amountDue)}</>} <StatusTag value={paying.paymentStatus} /></p>
          {paying.payments.length === 0 ? <p className="text-muted">No payments recorded.</p> : (
            <ul className="divide-y divide-line border-y border-line">
              {paying.payments.map((x) => (
                <li key={x.id} className="flex items-center gap-3 py-2">
                  <span className="min-w-0 flex-1">
                    <span className={`font-semibold tabular-nums ${x.type === 'REFUND' ? 'text-danger' : ''}`}>{x.type === 'REFUND' ? '− ' : ''}{inr(x.amount)}</span>
                    <span className="block text-sm text-muted">{fmtDate(x.paidOn)}{x.method ? `, ${x.method}` : ''}{x.note ? `, ${x.note}` : ''}</span>
                  </span>
                  <BusyButton className="btn btn-quiet btn-sm" aria-label="Delete payment"
                    onClick={async () => { if (!confirm('Delete this payment record?')) return; try { await api.del(`${base}/${paying.id}/payments/${x.id}`); await after() } catch (e) { toast.error(e) } }}><Trash2 size={14} /></BusyButton>
                </li>
              ))}
            </ul>
          )}
          <h3 className="mb-2 mt-4 font-sans text-base font-semibold">Record a payment</h3>
          <div className="grid grid-cols-2 gap-3">
            <Field label="Amount (₹)"><input className="input" type="number" min={1} value={pay.amount} onChange={(e) => setPay({ ...pay, amount: e.target.value })} /></Field>
            <Field label="Type"><Select value={pay.type} onChange={(v) => setPay({ ...pay, type: v })} options={['PAYMENT', 'REFUND']} /></Field>
            <Field label="Date"><input className="input" type="date" value={pay.paidOn} onChange={(e) => setPay({ ...pay, paidOn: e.target.value })} /></Field>
            <Field label="Method"><input className="input" value={pay.method} onChange={(e) => setPay({ ...pay, method: e.target.value })} placeholder="UPI, cash" /></Field>
            <Field label="Note" className="col-span-2"><input className="input" value={pay.note} onChange={(e) => setPay({ ...pay, note: e.target.value })} /></Field>
          </div>
          <div className="mt-4 flex justify-end gap-2"><button className="btn" onClick={() => setPayFor(null)}>Close</button><BusyButton className="btn btn-primary" onClick={addPayment}>Record {pay.type === 'REFUND' ? 'refund' : 'payment'}</BusyButton></div>
        </Modal>
      )}
    </div>
  )
}
