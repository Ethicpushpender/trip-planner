import { Download, Pencil, Plus, Trash2 } from 'lucide-react'
import { useEffect, useState } from 'react'
import { Bar, BarChart, CartesianGrid, Cell, Legend, Pie, PieChart, ResponsiveContainer, Tooltip, XAxis, YAxis } from 'recharts'
import { api, type BudgetLine, type BudgetSummary, type Vendor } from '../lib/api'
import { inr, label, numOrNull } from '../lib/format'
import { CATEGORY_COLORS, COST_BASES, COST_STATUSES } from '../lib/options'
import { BusyButton, Empty, ErrorNote, EstimateTag, Field, Loading, Modal, ProgressBar, Select, Stat, StatusTag, useLoad, useToast } from './ui'

interface Props {
  /** "/trips/12" or "/events/3": the API prefix that owns the expenses. */
  base: string
  categories: string[]
  peopleLabel: string
  /** Changes when the parent edits group size or dates, so the summary is refetched. */
  version: number
  onSettings: (contingencyPercent: number, advancePercent: number) => Promise<void>
  exportPath: string
}

type Draft = { id?: number; category: string; description: string; basis: string; unitAmount: string; quotedAmount: string; actualAmount: string; status: string; vendorId: string; notes: string }

const toDraft = (l: BudgetLine): Draft => ({
  id: l.id, category: l.category, description: l.description, basis: l.basis, unitAmount: String(l.unitAmount ?? 0),
  quotedAmount: l.quotedAmount == null ? '' : String(l.quotedAmount), actualAmount: l.actualAmount == null ? '' : String(l.actualAmount),
  status: l.status, vendorId: l.vendorId == null ? '' : String(l.vendorId), notes: l.notes ?? '',
})
const toBody = (d: Draft) => ({
  category: d.category, description: d.description, basis: d.basis, unitAmount: numOrNull(d.unitAmount) ?? 0, quotedAmount: numOrNull(d.quotedAmount),
  actualAmount: numOrNull(d.actualAmount), status: d.status, vendorId: numOrNull(d.vendorId), notes: d.notes || null,
})

export function BudgetPanel({ base, categories, peopleLabel, version, onSettings, exportPath }: Props) {
  const toast = useToast()
  const { data: b, error, loading, reload, set } = useLoad(() => api.get<BudgetSummary>(`${base}/budget`), [base, version])
  const { data: vendors } = useLoad(() => api.get<Vendor[]>('/vendors'), [])
  const [draft, setDraft] = useState<Draft | null>(null)
  const [contingency, setContingency] = useState('')
  const [advance, setAdvance] = useState('')

  useEffect(() => {
    if (b) { setContingency(String(b.contingencyPercent)); setAdvance(String(b.advancePercent)) }
  }, [b?.contingencyPercent, b?.advancePercent]) // eslint-disable-line react-hooks/exhaustive-deps

  if (loading && !b) return <Loading />
  if (error || !b) return <ErrorNote message={error ?? 'Could not load the budget.'} onRetry={reload} />

  async function save(d: Draft) {
    try {
      set(d.id ? await api.put<BudgetSummary>(`${base}/expenses/${d.id}`, toBody(d)) : await api.post<BudgetSummary>(`${base}/expenses`, toBody(d)))
      setDraft(null)
      toast.ok('Budget updated')
    } catch (e) { toast.error(e) }
  }

  /** Inline amount edit: commits on blur or Enter and recalculates everything from the server's answer. */
  async function commitAmount(line: BudgetLine, raw: string) {
    const value = numOrNull(raw)
    if (value == null || value < 0 || value === line.unitAmount) return
    await save({ ...toDraft(line), unitAmount: String(value) })
  }

  async function remove(line: BudgetLine) {
    if (!confirm(`Delete "${line.description}" from the budget?`)) return
    try { set(await api.del<BudgetSummary>(`${base}/expenses/${line.id}`)); toast.ok('Line deleted') } catch (e) { toast.error(e) }
  }

  async function saveSettings() {
    const c = numOrNull(contingency), a = numOrNull(advance)
    if (c == null || a == null || c < 0 || c > 100 || a < 0 || a > 100) { toast.error('Enter percentages between 0 and 100.'); return }
    if (c === b!.contingencyPercent && a === b!.advancePercent) return
    try { await onSettings(c, a); await reload() } catch (e) { toast.error(e) }
  }

  const over = b.budgetSet && !b.withinBudget
  const chartData = b.byCategory.map((c) => ({ name: label(c.category), key: c.category, Planned: c.planned, Actual: c.actual }))
  const unverifiedShare = b.subtotal > 0 ? Math.round((b.unverifiedAmount / b.subtotal) * 100) : 0

  return (
    <div className="space-y-5">
      {over ? (
        <div className="card border-danger bg-danger-soft p-4 text-danger" role="alert">
          <p className="text-lg font-semibold">Over budget by {inr(b.overrunAmount)}</p>
          <p>The plan costs {inr(b.total)} against a budget of {inr(b.budget)}. Reduce a line below, or raise the budget in trip details.</p>
        </div>
      ) : b.budgetSet && b.subtotal > 0 ? (
        <div className="card border-ok bg-ok-soft p-4 text-ok">
          <p className="text-lg font-semibold">Within budget, with {inr(b.headroomAmount)} to spare</p>
        </div>
      ) : null}

      <div className="grid grid-cols-2 gap-3 lg:grid-cols-4">
        <Stat label="Total estimated cost" value={inr(b.total)} hint={`Includes ${inr(b.contingencyAmount)} contingency`} tone={over ? 'danger' : undefined} />
        <Stat label={`Per person (${peopleLabel})`} value={inr(b.perPerson)} />
        <Stat label={`Per day (${b.days} day${b.days === 1 ? "" : "s"})`} value={inr(b.perDay)} />
        <Stat label="Actual spent so far" value={inr(b.actualTotal)} />
      </div>

      <div className="grid gap-4 lg:grid-cols-2">
        <div className="card space-y-4 p-4">
          <div>
            <div className="mb-1.5 flex items-baseline justify-between gap-2">
              <span className="font-semibold">Budget used</span>
              <span className={`tabular-nums ${over ? 'font-semibold text-danger' : 'text-muted'}`}>
                {b.budgetSet ? `${b.utilizationPercent}% of ${inr(b.budget)}` : 'No budget set'}
              </span>
            </div>
            <ProgressBar percent={b.utilizationPercent ?? 0} tone={over ? 'danger' : 'ok'} />
          </div>
          <div className="grid grid-cols-2 gap-3">
            <Field label="Contingency %">
              <input className="input" type="number" min={0} max={100} value={contingency} onChange={(e) => setContingency(e.target.value)} onBlur={saveSettings} />
            </Field>
            <Field label="Advance payment %" hint={b.advancePercent === 0 ? 'Set your own advance policy.' : undefined}>
              <input className="input" type="number" min={0} max={100} value={advance} onChange={(e) => setAdvance(e.target.value)} onBlur={saveSettings} />
            </Field>
          </div>
          <dl className="grid grid-cols-2 gap-x-4 gap-y-2">
            <dt className="text-muted">Advance required</dt><dd className="num font-semibold">{inr(b.advanceAmount)} <span className="font-normal text-muted">({inr(b.advancePerPerson)} each)</span></dd>
            <dt className="text-muted">Remaining payment</dt><dd className="num font-semibold">{inr(b.remainingAmount)}</dd>
            <dt className="text-muted">Backed by quotations</dt><dd className="num font-semibold text-ok">{inr(b.verifiedAmount)}</dd>
            <dt className="text-muted">Unverified estimates</dt><dd className="num font-semibold">{inr(b.unverifiedAmount)} <span className="font-normal text-muted">({unverifiedShare}%)</span></dd>
          </dl>
        </div>

        <div className="card p-4">
          <p className="mb-2 font-semibold">Cost by category</p>
          {chartData.length === 0 || b.subtotal === 0 ? <p className="text-muted">Add amounts to see the chart.</p> : (
            <div className="h-64">
              <ResponsiveContainer width="100%" height="100%">
                <PieChart>
                  <Pie data={chartData} dataKey="Planned" nameKey="name" innerRadius="48%" outerRadius="78%" paddingAngle={2} stroke="none">
                    {chartData.map((c) => <Cell key={c.key} fill={CATEGORY_COLORS[c.key] ?? '#8a979a'} />)}
                  </Pie>
                  <Tooltip formatter={(v: number) => inr(v)} contentStyle={{ background: 'var(--surface)', border: '1px solid var(--line)', borderRadius: 8, color: 'var(--text)' }} />
                  <Legend wrapperStyle={{ fontSize: 13 }} />
                </PieChart>
              </ResponsiveContainer>
            </div>
          )}
        </div>
      </div>

      {b.actualTotal > 0 && (
        <div className="card p-4">
          <p className="mb-2 font-semibold">Planned and actual by category</p>
          <div className="h-64">
            <ResponsiveContainer width="100%" height="100%">
              <BarChart data={chartData} margin={{ left: 8, right: 8 }}>
                <CartesianGrid strokeDasharray="3 3" stroke="var(--line)" vertical={false} />
                <XAxis dataKey="name" tick={{ fontSize: 12, fill: 'var(--muted)' }} interval={0} angle={-15} textAnchor="end" height={50} />
                <YAxis tick={{ fontSize: 12, fill: 'var(--muted)' }} tickFormatter={(v) => (v >= 1000 ? `${Math.round(v / 1000)}k` : v)} />
                <Tooltip formatter={(v: number) => inr(v)} contentStyle={{ background: 'var(--surface)', border: '1px solid var(--line)', borderRadius: 8, color: 'var(--text)' }} />
                <Legend wrapperStyle={{ fontSize: 13 }} />
                <Bar dataKey="Planned" fill="#1f7a8c" radius={[3, 3, 0, 0]} />
                <Bar dataKey="Actual" fill="#f2a007" radius={[3, 3, 0, 0]} />
              </BarChart>
            </ResponsiveContainer>
          </div>
        </div>
      )}

      <div className="card overflow-hidden">
        <div className="flex flex-wrap items-center justify-between gap-2 border-b border-line p-4">
          <div>
            <p className="font-semibold">Expense lines</p>
            <p className="text-sm text-muted">Type a new amount and press Enter; totals recalculate at once.</p>
          </div>
          <div className="flex gap-2">
            <BusyButton className="btn btn-sm" onClick={() => api.download(exportPath).catch(toast.error)}><Download size={15} /> PDF</BusyButton>
            <button className="btn btn-primary btn-sm" onClick={() => setDraft({ category: categories[0], description: '', basis: 'FIXED', unitAmount: '', quotedAmount: '', actualAmount: '', status: 'ESTIMATE', vendorId: '', notes: '' })}>
              <Plus size={15} /> Add expense
            </button>
          </div>
        </div>
        {b.lines.length === 0 ? (
          <div className="p-4"><Empty title="No expenses yet">Generate the plan to get estimates, or add your own lines and vendor quotations.</Empty></div>
        ) : (
          <div className="overflow-x-auto">
            <table className="table min-w-[760px]">
              <thead>
                <tr><th>Category</th><th>Description</th><th>Basis</th><th className="num">Unit amount</th><th className="num">Planned</th><th className="num">Actual</th><th>Status</th><th /></tr>
              </thead>
              <tbody>
                {b.lines.map((l) => (
                  <tr key={l.id}>
                    <td>
                      <span className="inline-flex items-center gap-2 whitespace-nowrap">
                        <span className="h-2.5 w-2.5 rounded-full" style={{ background: CATEGORY_COLORS[l.category] ?? '#8a979a' }} />{label(l.category)}
                      </span>
                    </td>
                    <td className="max-w-[260px]">
                      {l.description}
                      {l.vendorName && <span className="block text-sm text-muted">Vendor: {l.vendorName}</span>}
                    </td>
                    <td className="whitespace-nowrap text-sm text-muted">{l.quotedAmount != null ? 'Vendor quotation' : label(l.basis)}</td>
                    <td className="num">
                      {l.quotedAmount != null ? <span className="text-muted">{inr(l.quotedAmount)}</span> : (
                        <input key={`${l.id}-${l.unitAmount}`} className="input input-sm num w-28" type="number" min={0} defaultValue={l.unitAmount}
                          aria-label={`Unit amount for ${l.description}`}
                          onBlur={(e) => commitAmount(l, e.target.value)} onKeyDown={(e) => { if (e.key === 'Enter') (e.target as HTMLInputElement).blur() }} />
                      )}
                    </td>
                    <td className="num font-semibold">{inr(l.plannedAmount)}</td>
                    <td className="num">{l.actualAmount != null ? inr(l.actualAmount) : <span className="text-muted">—</span>}</td>
                    <td>{l.verified ? <StatusTag value={l.status} /> : <EstimateTag text="Estimate" />}</td>
                    <td className="whitespace-nowrap">
                      <button className="btn btn-quiet btn-sm" onClick={() => setDraft(toDraft(l))} aria-label={`Edit ${l.description}`}><Pencil size={15} /></button>
                      <button className="btn btn-quiet btn-danger btn-sm" onClick={() => remove(l)} aria-label={`Delete ${l.description}`}><Trash2 size={15} /></button>
                    </td>
                  </tr>
                ))}
              </tbody>
              <tfoot>
                <tr><td colSpan={4} className="font-semibold">Subtotal</td><td className="num font-semibold">{inr(b.subtotal)}</td><td className="num">{inr(b.actualTotal)}</td><td colSpan={2} /></tr>
                <tr><td colSpan={4}>Contingency ({b.contingencyPercent}%)</td><td className="num">{inr(b.contingencyAmount)}</td><td colSpan={3} /></tr>
                <tr><td colSpan={4} className="text-lg font-semibold">Total</td><td className={`num text-lg font-semibold ${over ? 'text-danger' : ''}`}>{inr(b.total)}</td><td colSpan={3} /></tr>
              </tfoot>
            </table>
          </div>
        )}
      </div>
      <p className="text-sm text-muted">Lines marked Estimate are planning figures, not vendor prices. Enter a vendor quotation on a line to mark it Quoted, and set it to Confirmed once booked.</p>

      {draft && (
        <Modal title={draft.id ? 'Edit expense' : 'Add expense'} onClose={() => setDraft(null)}>
          <div className="grid gap-3 sm:grid-cols-2">
            <Field label="Category"><Select value={draft.category} onChange={(v) => setDraft({ ...draft, category: v })} options={categories} /></Field>
            <Field label="How the amount scales"><Select value={draft.basis} onChange={(v) => setDraft({ ...draft, basis: v })} options={COST_BASES} /></Field>
            <Field label="Description" className="sm:col-span-2">
              <input className="input" value={draft.description} onChange={(e) => setDraft({ ...draft, description: e.target.value })} placeholder="45-seater bus, round trip" />
            </Field>
            <Field label="Estimated unit amount (₹)"><input className="input" type="number" min={0} value={draft.unitAmount} onChange={(e) => setDraft({ ...draft, unitAmount: e.target.value })} /></Field>
            <Field label="Vendor quotation, total (₹)" hint="Optional. Replaces the estimate.">
              <input className="input" type="number" min={0} value={draft.quotedAmount} onChange={(e) => setDraft({ ...draft, quotedAmount: e.target.value })} />
            </Field>
            <Field label="Actual spent (₹)"><input className="input" type="number" min={0} value={draft.actualAmount} onChange={(e) => setDraft({ ...draft, actualAmount: e.target.value })} /></Field>
            <Field label="Status"><Select value={draft.status} onChange={(v) => setDraft({ ...draft, status: v })} options={COST_STATUSES} /></Field>
            <Field label="Vendor" hint="Manage vendors under Budget & Expenses." className="sm:col-span-2">
              <Select value={draft.vendorId} onChange={(v) => setDraft({ ...draft, vendorId: v })}
                options={[{ value: '', label: 'No vendor' }, ...(vendors ?? []).map((v) => ({ value: String(v.id), label: v.name }))]} />
            </Field>
            <Field label="Notes" className="sm:col-span-2"><textarea className="input" rows={2} value={draft.notes} onChange={(e) => setDraft({ ...draft, notes: e.target.value })} /></Field>
          </div>
          <div className="mt-5 flex justify-end gap-2">
            <button className="btn" onClick={() => setDraft(null)}>Cancel</button>
            <BusyButton className="btn btn-primary" disabled={!draft.description.trim()} onClick={() => save(draft)}>Save expense</BusyButton>
          </div>
        </Modal>
      )}
    </div>
  )
}
