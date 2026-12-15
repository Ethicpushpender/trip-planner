import { Download, Plus, RefreshCw, Trash2 } from 'lucide-react'
import { useState } from 'react'
import { api, type PackingItem, type Trip } from '../lib/api'
import { packedPercent } from '../lib/format'
import { PACKING_CATEGORIES } from '../lib/options'
import { BusyButton, Empty, ProgressBar, Select, useToast } from './ui'

export function PackingTab({ trip, onChange, onRegenerate, busy }: { trip: Trip; onChange: (t: Trip) => void; onRegenerate: () => void; busy: boolean }) {
  const toast = useToast()
  const [name, setName] = useState('')
  const [category, setCategory] = useState(PACKING_CATEGORIES[0])
  const base = `/trips/${trip.id}/packing`
  const items = trip.packingItems
  const setItems = (packingItems: PackingItem[]) => onChange({ ...trip, packingItems })
  const percent = packedPercent(items)
  const categories = [...PACKING_CATEGORIES, ...new Set(items.map((i) => i.category).filter((c) => !PACKING_CATEGORIES.includes(c)))]

  async function toggle(item: PackingItem) {
    setItems(items.map((i) => (i.id === item.id ? { ...i, packed: !i.packed } : i))) // optimistic; rolled back on failure
    try { await api.put(`${base}/${item.id}`, { category: item.category, name: item.name, note: item.note ?? '', packed: !item.packed }) }
    catch (e) { setItems(items); toast.error(e) }
  }
  async function add() {
    if (!name.trim()) return
    try {
      const created = await api.post<PackingItem>(base, { category, name: name.trim(), note: '', packed: false })
      setItems([...items, created]); setName('')
    } catch (e) { toast.error(e) }
  }
  async function remove(item: PackingItem) {
    try { await api.del(`${base}/${item.id}`); setItems(items.filter((i) => i.id !== item.id)) } catch (e) { toast.error(e) }
  }

  return (
    <div className="space-y-4">
      <div className="card p-4">
        <div className="mb-2 flex flex-wrap items-baseline justify-between gap-2">
          <p className="text-lg font-semibold">{items.length === 0 ? 'Nothing on the list yet' : `${percent}% packed`}</p>
          <p className="text-muted tabular-nums">{items.filter((i) => i.packed).length} of {items.length} items</p>
        </div>
        <ProgressBar percent={percent} tone={percent === 100 && items.length > 0 ? 'ok' : 'brand'} />
      </div>

      <form className="flex flex-wrap gap-2" onSubmit={(e) => { e.preventDefault(); void add() }}>
        <input className="input min-w-0 flex-1 basis-48" placeholder="Add an item" value={name} onChange={(e) => setName(e.target.value)} aria-label="Item name" maxLength={200} />
        <Select className="input w-auto" aria-label="Category" value={category} onChange={setCategory} options={PACKING_CATEGORIES.map((c) => ({ value: c, label: c }))} />
        <button className="btn btn-primary" type="submit" disabled={!name.trim()}><Plus size={16} /> Add item</button>
        <button className="btn" type="button" disabled={busy} onClick={onRegenerate}><RefreshCw size={16} /> {items.length ? 'Regenerate list' : 'Suggest a list'}</button>
        <BusyButton className="btn" type="button" disabled={items.length === 0} onClick={() => api.download(`/trips/${trip.id}/export/packing.pdf`).catch((e) => toast.error(e))}><Download size={16} /> PDF</BusyButton>
      </form>

      {items.length === 0 ? <Empty title="No packing list yet">Ask for a suggested list based on the trip, or add your own items above.</Empty> : (
        <div className="grid gap-4 md:grid-cols-2">
          {categories.map((c) => {
            const group = items.filter((i) => i.category === c)
            if (group.length === 0) return null
            return (
              <section key={c} className="card p-4">
                <h3 className="mb-2 flex items-baseline justify-between font-sans text-lg font-semibold">{c}<span className="text-sm font-normal text-muted tabular-nums">{group.filter((i) => i.packed).length}/{group.length}</span></h3>
                <ul className="divide-y divide-line">
                  {group.map((i) => (
                    <li key={i.id} className="flex items-start gap-3 py-2">
                      <label className="flex min-w-0 flex-1 cursor-pointer items-start gap-3">
                        <input type="checkbox" className="mt-1.5 h-4 w-4 accent-[var(--brand)]" checked={i.packed} onChange={() => toggle(i)} />
                        <span className="min-w-0">
                          <span className={i.packed ? 'text-muted line-through' : ''}>{i.name}</span>
                          {i.source === 'MANUAL' && <span className="tag tag-neutral ml-2">Added by you</span>}
                          {i.note && <span className="block text-sm text-muted">{i.note}</span>}
                        </span>
                      </label>
                      <button className="btn btn-quiet btn-sm" onClick={() => remove(i)} aria-label={`Delete ${i.name}`}><Trash2 size={14} /></button>
                    </li>
                  ))}
                </ul>
              </section>
            )
          })}
        </div>
      )}
    </div>
  )
}
