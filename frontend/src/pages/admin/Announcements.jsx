import { useEffect, useState } from 'react'
import { Megaphone } from 'lucide-react'
import DashboardLayout from '../../components/layout/DashboardLayout'
import { EmptyState, ErrorNotice, LoadingSkeleton, PageHeader } from '../../components/portal/PortalUI'
import { json, request } from '../../services/api'

const api = '/api/admin/announcements'
const categories = { ANNOUNCEMENT: 'Announcement', DEADLINE: 'Deadline', SYSTEM: 'System' }
const priorities = { LOW: 'Low', NORMAL: 'Normal', HIGH: 'High', URGENT: 'Urgent' }
const audiences = {
  ALL: 'All users',
  STUDENTS: 'All students',
  FACULTY: 'All faculty',
  DIVISION: 'Selected division',
  ACADEMIC_YEAR: 'Selected academic year',
  GROUP: 'Selected project group',
  USERS: 'Selected accounts',
}
const emptyDraft = {
  title: '', message: '', category: 'ANNOUNCEMENT', priority: 'NORMAL', audience: 'ALL',
  academicYear: '', division: '', groupNumber: '', recipientIds: [], publishAt: '', expiresAt: '',
}
const secondary = 'rounded-lg border border-[#E4E8FA] px-3 py-2 text-sm font-semibold text-[#315BDB] disabled:opacity-50'

function localInput(value) {
  if (!value) return ''
  const date = new Date(value)
  const localDate = new Date(date.getTime() - date.getTimezoneOffset() * 60000)
  return localDate.toISOString().slice(0, 16)
}

function displayDate(value) {
  return value ? new Date(value).toLocaleString([], { dateStyle: 'medium', timeStyle: 'short' }) : ''
}

function SelectField({ label, value, onChange, options, required = true }) {
  return <label className="block text-sm font-medium text-[#172554]">
    {label}
    <select className="input-field mt-1 text-sm" value={value} required={required} onChange={event => onChange(event.target.value)}>
      {Object.entries(options).map(([key, caption]) => <option key={key} value={key}>{caption}</option>)}
    </select>
  </label>
}

function ScopeField({ label, value, onChange, values }) {
  return <label className="block text-sm font-medium text-[#172554]">
    {label}
    <select className="input-field mt-1 text-sm" value={value} required onChange={event => onChange(event.target.value)}>
      <option value="">Select an option</option>
      {values.map(entry => <option key={entry} value={entry}>{entry}</option>)}
    </select>
  </label>
}

function AccountPicker({ selected, onChange }) {
  const [search, setSearch] = useState('')
  const [page, setPage] = useState(0)
  const [result, setResult] = useState(null)
  const [names, setNames] = useState({})
  const [error, setError] = useState('')
  useEffect(() => {
    const controller = new AbortController()
    const timer = window.setTimeout(async () => {
      try {
        const query = new URLSearchParams({ query: search, page })
        const data = await request(`${api}/accounts?${query}`, { signal: controller.signal })
        if (controller.signal.aborted) return
        setResult(data)
        setNames(previous => ({ ...previous, ...Object.fromEntries(data.content.map(account => [account.id, account.name])) }))
        setError('')
      } catch (err) {
        if (!controller.signal.aborted) setError(err.message)
      }
    }, 250)
    return () => { window.clearTimeout(timer); controller.abort() }
  }, [search, page])
  return <fieldset className="space-y-2 rounded-xl border border-[#E4E8FA] p-3">
    <legend className="px-1 text-sm font-semibold text-[#172554]">Recipients ({selected.length})</legend>
    <input aria-label="Search accounts" value={search} maxLength={150} placeholder="Search name or email" className="input-field text-sm"
      onChange={event => { setSearch(event.target.value); setPage(0); setResult(null) }} />
    <ErrorNotice message={error} />
    {selected.length > 0 && <div className="flex flex-wrap gap-1.5">
      {selected.map(id => <button key={id} type="button" onClick={() => onChange(selected.filter(value => value !== id))}
        className="rounded-full bg-indigo-50 px-2.5 py-1 text-xs text-indigo-700" aria-label={`Remove ${names[id] || id}`}>{names[id] || id} ×</button>)}
    </div>}
    {result ? <div className="max-h-44 divide-y divide-[#E4E8FA] overflow-y-auto">
      {result.content.length ? result.content.map(account => <label key={account.id} className="flex items-start gap-2 px-1 py-2 text-sm">
        <input type="checkbox" checked={selected.includes(account.id)} disabled={selected.length >= 200 && !selected.includes(account.id)}
          className="mt-0.5" onChange={event => onChange(event.target.checked ? [...selected, account.id] : selected.filter(id => id !== account.id))} />
        <span className="min-w-0 break-all">{account.name}<span className="block text-xs text-slate-500">{account.email} · {account.role}</span></span>
      </label>) : <p className="text-sm text-slate-500">No matching accounts.</p>}
    </div> : !error && <p role="status" className="text-sm text-slate-500">Loading accounts…</p>}
    {result?.totalPages > 1 && <div className="flex items-center justify-between gap-2">
      <button type="button" className={secondary} disabled={page === 0} onClick={() => setPage(page - 1)}>Previous</button>
      <span className="text-xs text-slate-500">Page {page + 1} of {result.totalPages}</span>
      <button type="button" className={secondary} disabled={page + 1 >= result.totalPages} onClick={() => setPage(page + 1)}>Next</button>
    </div>}
  </fieldset>
}

export default function Announcements() {
  const [form, setForm] = useState(emptyDraft)
  const [editing, setEditing] = useState(null)
  const [groups, setGroups] = useState([])
  const [announcements, setAnnouncements] = useState(null)
  const [page, setPage] = useState(0)
  const [revision, setRevision] = useState(0)
  const [busy, setBusy] = useState(false)
  const [formError, setFormError] = useState('')
  const [listError, setListError] = useState('')
  const [scopeError, setScopeError] = useState('')
  const [notice, setNotice] = useState('')

  useEffect(() => {
    const controller = new AbortController()
    request('/api/admin/groups', { signal: controller.signal }).then(setGroups)
      .catch(err => { if (!controller.signal.aborted) setScopeError(err.message) })
    return () => controller.abort()
  }, [])

  useEffect(() => {
    const controller = new AbortController()
    setListError('')
    request(`${api}?page=${page}`, { signal: controller.signal }).then(setAnnouncements)
      .catch(err => { if (!controller.signal.aborted) setListError(err.message) })
    return () => controller.abort()
  }, [page, revision])

  const refresh = () => setRevision(value => value + 1)
  const reset = () => { setForm(emptyDraft); setEditing(null); setFormError('') }
  const change = (field, value) => setForm(previous => ({ ...previous, [field]: value }))
  const startEdit = item => {
    setEditing(item.id)
    setForm({
      ...emptyDraft, title: item.title, message: item.message, category: item.category, priority: item.priority,
      audience: item.audience, recipientIds: item.recipientIds,
      academicYear: item.academicYear || '', division: item.division || '', groupNumber: item.groupNumber || '',
      publishAt: localInput(item.publishAt), expiresAt: localInput(item.expiresAt),
    })
    setFormError('')
    document.getElementById('announcement-title')?.focus()
  }
  const submit = async event => {
    event.preventDefault()
    setFormError('')
    setNotice('')
    if (form.audience === 'USERS' && !form.recipientIds.length) return setFormError('Select at least one account.')
    setBusy(true)
    try {
      const details = {
        ...form,
        groupNumber: form.groupNumber ? Number(form.groupNumber) : null,
        publishAt: form.publishAt ? new Date(form.publishAt).toISOString() : null,
        expiresAt: form.expiresAt ? new Date(form.expiresAt).toISOString() : null,
      }
      await request(editing ? `${api}/${editing}` : api, { method: editing ? 'PUT' : 'POST', ...json(details) })
      setNotice('Draft saved.')
      reset()
      if (page !== 0 && !editing) setPage(0)
      else refresh()
    } catch (err) {
      setFormError(err.message)
    } finally {
      setBusy(false)
    }
  }
  const act = async (item, action) => {
    if (action === 'publish' && !window.confirm(`Publish “${item.title}” to ${audiences[item.audience].toLowerCase()}?`)) return
    setBusy(true)
    setListError('')
    setNotice('')
    try {
      const updated = await request(`${api}/${item.id}/${action}`, { method: 'POST' })
      setNotice(updated.status === 'SCHEDULED' ? 'Announcement scheduled.' : updated.status === 'DRAFT' ? 'Announcement returned to drafts.' : 'Announcement published.')
      if (editing === item.id) reset()
      refresh()
    } catch (err) {
      setListError(err.message)
    } finally {
      setBusy(false)
    }
  }

  const scopeVisible = ['ACADEMIC_YEAR', 'DIVISION', 'GROUP'].includes(form.audience)
  const needsYear = form.audience === 'ACADEMIC_YEAR' || form.audience === 'GROUP'
  const needsDivision = form.audience === 'DIVISION' || form.audience === 'GROUP'
  const years = [...new Set(groups.map(group => group.academicYear))].sort().reverse()
  const divisions = [...new Set(groups.filter(group => !needsYear || group.academicYear === form.academicYear).map(group => group.division))].sort()
  const groupNumbers = groups.filter(group => group.academicYear === form.academicYear && group.division === form.division)
    .map(group => group.groupNumber).sort((a, b) => a - b)
  return <DashboardLayout>
    <PageHeader eyebrow="Administration" title="Announcements" description="Draft and publish notices to the project users they affect." />
    {notice && <p role="status" className="mb-5 rounded-xl bg-emerald-50 px-4 py-3 text-sm text-emerald-800">{notice}</p>}
    <div className="grid gap-6 xl:grid-cols-[minmax(0,1fr)_minmax(0,1.1fr)]">
      <section className="card self-start p-5 sm:p-6">
        <h2 className="mb-4 flex items-center gap-2 font-semibold text-[#172554]"><Megaphone size={18} />{editing ? 'Edit draft' : 'New announcement'}</h2>
        <ErrorNotice message={formError} />
        <form onSubmit={submit} className="space-y-4">
          <label className="block text-sm font-medium text-[#172554]">Title
            <input id="announcement-title" className="input-field mt-1 text-sm" required maxLength={255} value={form.title} onChange={e => change('title', e.target.value)} />
          </label>
          <label className="block text-sm font-medium text-[#172554]">Message
            <textarea className="input-field mt-1 text-sm" required maxLength={4000} rows={4} value={form.message} onChange={e => change('message', e.target.value)} />
          </label>
          <div className="grid gap-3 sm:grid-cols-2">
            <SelectField label="Category" value={form.category} onChange={value => change('category', value)} options={categories} />
            <SelectField label="Priority" value={form.priority} onChange={value => change('priority', value)} options={priorities} />
          </div>
          <SelectField label="Audience" value={form.audience} onChange={audience => setForm(previous => ({ ...previous, audience, academicYear: '', division: '', groupNumber: '', recipientIds: [] }))} options={audiences} />
          {scopeVisible && <ErrorNotice message={scopeError} />}
          {needsYear && <ScopeField label="Academic year" value={form.academicYear} values={years}
            onChange={academicYear => setForm(previous => ({ ...previous, academicYear, division: '', groupNumber: '' }))} />}
          {needsDivision && <ScopeField label="Division" value={form.division} values={divisions}
            onChange={division => setForm(previous => ({ ...previous, division, groupNumber: '' }))} />}
          {form.audience === 'GROUP' && <ScopeField label="Group" value={form.groupNumber} values={groupNumbers} onChange={value => change('groupNumber', value)} />}
          {form.audience === 'USERS' && <AccountPicker selected={form.recipientIds} onChange={ids => change('recipientIds', ids)} />}
          <div className="grid gap-3 sm:grid-cols-2">
            <label className="min-w-0 text-sm font-medium text-[#172554]">Publish time (optional)
              <input type="datetime-local" className="input-field mt-1 text-sm" value={form.publishAt} onChange={e => change('publishAt', e.target.value)} />
            </label>
            <label className="min-w-0 text-sm font-medium text-[#172554]">Expiration (optional)
              <input type="datetime-local" className="input-field mt-1 text-sm" value={form.expiresAt} onChange={e => change('expiresAt', e.target.value)} />
            </label>
          </div>
          <p className="text-xs text-slate-500">Times use your device’s time zone. Saving a draft does not send notifications.</p>
          <div className="flex gap-2">
            <button className="btn-primary text-sm disabled:opacity-50" disabled={busy}>{busy ? 'Working…' : 'Save draft'}</button>
            {editing && <button type="button" className={secondary} disabled={busy} onClick={reset}>Cancel edit</button>}
          </div>
        </form>
      </section>
      <section className="card overflow-hidden">
        <div className="flex items-center justify-between gap-2 border-b border-[#E4E8FA] p-5">
          <h2 className="font-semibold text-[#172554]">Publication history</h2>
          <button type="button" className={secondary} disabled={busy} onClick={refresh}>Refresh</button>
        </div>
        {listError && <div className="px-5 pt-4"><ErrorNotice message={listError} onRetry={refresh} /></div>}
        {!announcements ? (!listError && <LoadingSkeleton rows={3} />) : announcements.content.length ? <>
          <ul className="divide-y divide-[#E4E8FA]">
            {announcements.content.map(item => {
              const expired = item.status === 'EXPIRED' || (item.status === 'PUBLISHED' && item.expiresAt && new Date(item.expiresAt) <= new Date())
              return <li key={item.id} className="space-y-2 p-5">
                <div className="flex flex-wrap items-center justify-between gap-2">
                  <h3 className="min-w-0 break-words font-semibold text-[#172554]">{item.title}</h3>
                  <span className="rounded-full bg-indigo-50 px-2 py-1 text-xs font-semibold capitalize text-indigo-700">{expired ? 'Expired' : item.status.toLowerCase()}</span>
                </div>
                <p className="whitespace-pre-wrap break-words text-sm text-slate-700">{item.message}</p>
                <p className="text-xs text-slate-500">{categories[item.category]} · {priorities[item.priority]} · {audiences[item.audience]}{item.groupNumber ? ` ${item.groupNumber}` : ''}{item.division ? ` · Division ${item.division}` : ''}{item.academicYear ? ` · ${item.academicYear}` : ''}</p>
                {item.publishAt && !item.publishedAt && <p className="text-xs text-slate-500">Publish time {displayDate(item.publishAt)}</p>}
                {item.publishedAt && <p className="text-xs text-slate-500">Published {displayDate(item.publishedAt)} · {item.recipientCount} eligible accounts</p>}
                {item.expiresAt && <p className="text-xs text-slate-500">Expires {displayDate(item.expiresAt)}</p>}
                {item.status === 'DRAFT' && <div className="flex gap-2">
                  <button type="button" className={secondary} disabled={busy} onClick={() => startEdit(item)}>Edit draft</button>
                  <button type="button" className={secondary} disabled={busy || editing === item.id} onClick={() => act(item, 'publish')}>{item.publishAt && new Date(item.publishAt) > new Date() ? 'Schedule' : 'Publish'}</button>
                </div>}
                {item.status === 'SCHEDULED' && <button type="button" className={secondary} disabled={busy} onClick={() => act(item, 'unschedule')}>Return to draft</button>}
              </li>
            })}
          </ul>
          {announcements.totalPages > 1 && <div className="flex items-center justify-between gap-2 border-t border-[#E4E8FA] p-5">
            <button className={secondary} disabled={page === 0 || busy} onClick={() => setPage(page - 1)}>Previous</button>
            <span className="text-xs text-slate-500">Page {page + 1} of {announcements.totalPages}</span>
            <button className={secondary} disabled={page + 1 >= announcements.totalPages || busy} onClick={() => setPage(page + 1)}>Next</button>
          </div>}
        </> : <EmptyState icon={Megaphone} title="No announcements yet" description="Save a draft to create your first announcement." />}
      </section>
    </div>
  </DashboardLayout>
}
