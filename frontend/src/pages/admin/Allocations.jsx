import { useEffect, useMemo, useState } from 'react'
import { Link } from 'react-router-dom'
import { Award, GraduationCap, LayoutDashboard, Users } from 'lucide-react'
import DashboardLayout from '../../components/layout/DashboardLayout'
import { createAllocation, deleteAllocation, fetchAllocations, fetchAllocationAccounts, importAllocations, updateAllocation, assignGroupGuide } from '../../services/api'

const sidebar = [
  { icon: LayoutDashboard, label: 'Dashboard', path: '/admin/dashboard' },
  { icon: Award, label: 'Evaluation Rubrics', path: '/admin/rubrics' },
  { icon: GraduationCap, label: 'Student & Group Allocation', path: '/admin/allocations' },
]
const empty = { rollNumber: '', studentName: '', division: 'A', branch: 'Computer Engineering', academicYear: '2026-2027', groupNumber: '', facultyGuideName: '', facultyGuideId: '', studentUserId: '' }
const columns = ['roll_number', 'student_name', 'division', 'branch', 'academic_year', 'group_number', 'faculty_guide_name']

function csvRows(text) {
  const rows = []; let row = [], field = '', quoted = false
  for (let i = 0; i < text.length; i++) {
    const c = text[i]
    if (c === '"' && quoted && text[i + 1] === '"') { field += '"'; i++ }
    else if (c === '"') quoted = !quoted
    else if (c === ',' && !quoted) { row.push(field); field = '' }
    else if ((c === '\n' || c === '\r') && !quoted) {
      if (c === '\r' && text[i + 1] === '\n') i++
      row.push(field); if (row.some(value => value.trim())) rows.push(row)
      row = []; field = ''
    } else field += c
  }
  row.push(field); if (row.some(value => value.trim())) rows.push(row)
  return rows
}
function parsePreview(text) {
  const rows = csvRows(text.replace(/^\uFEFF/, ''))
  const headers = rows.shift()?.map(x => x.trim()) || []
  if (!columns.every(name => headers.includes(name))) throw new Error(`CSV must contain: ${columns.join(', ')}`)
  const seen = new Set(), guides = new Map()
  return rows.map((cells, i) => {
    const raw = Object.fromEntries(headers.map((header, n) => [header, (cells[n] || '').trim()]))
    const record = { rollNumber: raw.roll_number, studentName: raw.student_name, division: raw.division,
      branch: raw.branch, academicYear: raw.academic_year, groupNumber: Number(raw.group_number),
      facultyGuideName: raw.faculty_guide_name, facultyGuideId: '', studentUserId: '' }
    const issues = []
    if (!/^BECO\d{4}[A-Z]\d{3}$/i.test(record.rollNumber)) issues.push('Incomplete or invalid roll number')
    if (record.rollNumber.slice(8, 9).toUpperCase() !== record.division.toUpperCase()) issues.push('Division does not match roll number')
    if (!record.studentName || !record.branch || !record.facultyGuideName || !Number.isInteger(record.groupNumber) || record.groupNumber < 1) issues.push('Required field missing')
    if (!/^\d{4}-\d{4}$/.test(record.academicYear)) issues.push('Invalid academic year')
    const rollKey = `${record.academicYear}|${record.rollNumber.toUpperCase()}`
    if (seen.has(rollKey)) issues.push('Duplicate roll number in file')
    seen.add(rollKey)
    const groupKey = `${record.academicYear}|${record.division}|${record.groupNumber}`
    if (guides.has(groupKey) && guides.get(groupKey).toLowerCase() !== record.facultyGuideName.toLowerCase()) issues.push('Guide conflicts within group')
    guides.set(groupKey, record.facultyGuideName)
    if (raw.verification_note) issues.push(raw.verification_note)
    return { record, issues, sourceRow: raw.source_row || i + 2 }
  })
}
function downloadCsv(records) {
  const header = columns.join(',')
  const field = value => `"${String(value ?? '').replaceAll('"', '""')}"`
  const lines = records.map(r => [r.rollNumber, r.studentName, r.division, r.branch, r.academicYear, r.groupNumber, r.facultyGuideName].map(field).join(','))
  const url = URL.createObjectURL(new Blob([[header, ...lines].join('\r\n')], { type: 'text/csv;charset=utf-8' }))
  const link = document.createElement('a'); link.href = url; link.download = 'student_group_allocations.csv'; link.click(); URL.revokeObjectURL(url)
}

export default function Allocations() {
  const [records, setRecords] = useState([]), [preview, setPreview] = useState([])
  const [accounts, setAccounts] = useState({ students: [], faculty: [] })
  const [form, setForm] = useState(empty), [editing, setEditing] = useState(null)
  const [query, setQuery] = useState(''), [division, setDivision] = useState(''), [year, setYear] = useState('')
  const [message, setMessage] = useState(''), [busy, setBusy] = useState(false)
  const reload = async () => setRecords(await fetchAllocations())
  useEffect(() => { reload().catch(error => setMessage(error.message)); fetchAllocationAccounts().then(setAccounts).catch(() => {}) }, [])
  const filtered = useMemo(() => records.filter(r => (!division || r.division === division) && (!year || r.academicYear === year)
    && (!query || [r.rollNumber, r.studentName, r.facultyGuideName, String(r.groupNumber)].some(value => value?.toLowerCase().includes(query.toLowerCase())))), [records, query, division, year])
  const groups = new Set(records.map(r => `${r.academicYear}|${r.division}|${r.groupNumber}`))
  const stats = [records.length, groups.size, new Set(records.map(r => r.division)).size, new Set(records.map(r => r.facultyGuideName)).size]
  const labels = ['Total Students', 'Total Groups', 'Total Divisions', 'Assigned Faculty Guides']
  const save = async event => {
    event.preventDefault(); setBusy(true); setMessage('')
    try { const data = { ...form, groupNumber: Number(form.groupNumber) }; editing ? await updateAllocation(editing, data) : await createAllocation(data)
      await reload(); setEditing(null); setForm(empty); setMessage('Allocation saved.') }
    catch (error) { setMessage(error.message) } finally { setBusy(false) }
  }
  const remove = async id => {
    if (!window.confirm('Delete this allocation?')) return
    try { await deleteAllocation(id); await reload(); setMessage('Allocation deleted.') } catch (error) { setMessage(error.message) }
  }
  const importFile = async file => {
    setMessage(''); if (!file) return
    try { setPreview(parsePreview(await file.text())) } catch (error) { setPreview([]); setMessage(error.message) }
  }
  const confirmImport = async () => {
    const valid = preview.filter(r => !r.issues.length).map(r => r.record)
    if (!valid.length) return
    if (!window.confirm(`Import ${valid.length} verified rows? ${preview.length - valid.length} flagged rows will remain outside the database.`)) return
    setBusy(true); setMessage('')
    try { const result = await importAllocations(valid); await reload(); setPreview([]); setMessage(`${result.imported} allocations imported. Flagged rows were not imported.`) }
    catch (error) { setMessage(error.message) } finally { setBusy(false) }
  }
  const changeGuide = async row => {
    const facultyGuideName = window.prompt(`New guide for division ${row.division}, group ${row.groupNumber} (${row.academicYear})`, row.facultyGuideName)
    if (!facultyGuideName || facultyGuideName === row.facultyGuideName) return
    try { await assignGroupGuide(row.groupNumber, { academicYear: row.academicYear, division: row.division, facultyGuideName }); await reload(); setMessage('Guide updated for the whole group.') }
    catch (error) { setMessage(error.message) }
  }
  return <DashboardLayout sidebarItems={sidebar}>
    <div className="mb-6"><Link className="text-sm text-indigo-600" to="/admin/dashboard">← Admin dashboard</Link><h1 className="text-2xl font-bold text-navy-900 mt-2">Student & Group Allocation</h1><p className="text-sm text-gray-500">Review official groups, link accounts and manage faculty guides.</p></div>
    <div className="grid grid-cols-2 lg:grid-cols-4 gap-4 mb-6">{stats.map((count, i) => <div key={labels[i]} className="card p-5"><p className="text-2xl font-bold text-navy-900">{count}</p><p className="text-sm text-gray-500">{labels[i]}</p></div>)}</div>
    <section className="card p-5 mb-6"><h2 className="font-semibold text-navy-900">Import verified CSV</h2><p className="text-sm text-gray-500 mt-1">Choose the reviewed allocation CSV. Invalid or uncertain rows stay out of the database. Confirm the preview before importing.</p><input className="mt-3 block text-sm" type="file" accept=".csv,text/csv" onChange={event => importFile(event.target.files?.[0])} />
      {!!preview.length && <div className="mt-4"><p className="text-sm font-medium">{preview.length} rows · {preview.filter(r => !r.issues.length).length} valid · {preview.filter(r => r.issues.length).length} need verification</p><div className="max-h-64 overflow-auto mt-2 border rounded-lg"><table className="w-full text-sm"><thead className="bg-gray-50"><tr>{['PDF row','Roll','Student','Div','Group','Guide','Status'].map(h => <th key={h} className="text-left p-2">{h}</th>)}</tr></thead><tbody>{preview.map((r,i) => <tr key={i} className="border-t"><td className="p-2">{r.sourceRow}</td><td className="p-2">{r.record.rollNumber}</td><td className="p-2">{r.record.studentName}</td><td className="p-2">{r.record.division || '—'}</td><td className="p-2">{r.record.groupNumber}</td><td className="p-2">{r.record.facultyGuideName}</td><td className={`p-2 ${r.issues.length ? 'text-amber-700' : 'text-green-700'}`}>{r.issues.join('; ') || 'Ready'}</td></tr>)}</tbody></table></div><button disabled={busy || !preview.some(r => !r.issues.length)} onClick={confirmImport} className="mt-3 rounded-lg bg-indigo-600 text-white px-4 py-2 disabled:opacity-50">Confirm valid rows</button></div>}
    </section>
    <section className="card p-5 mb-6"><h2 className="font-semibold text-navy-900">{editing ? 'Edit allocation' : 'Add student allocation'}</h2><form onSubmit={save} className="grid sm:grid-cols-2 lg:grid-cols-4 gap-3 mt-3">{[['rollNumber','Roll number'],['studentName','Student name'],['division','Division'],['branch','Branch'],['academicYear','Academic year'],['groupNumber','Group number'],['facultyGuideName','Faculty guide']].map(([key,label]) => <label key={key} className="text-xs text-gray-600">{label}<input required type={key === 'groupNumber' ? 'number' : 'text'} value={form[key]} onChange={event => setForm({ ...form, [key]: event.target.value })} className="block mt-1 w-full rounded-lg border border-gray-200 px-3 py-2 text-sm" /></label>)}<label className="text-xs text-gray-600">Faculty account<select value={form.facultyGuideId} onChange={event => { const chosen = accounts.faculty.find(a => a.id === event.target.value); setForm({ ...form, facultyGuideId: event.target.value, facultyGuideName: chosen?.name || form.facultyGuideName }) }} className="block mt-1 w-full rounded-lg border px-3 py-2 text-sm"><option value="">No matching account</option>{accounts.faculty.map(a => <option key={a.id} value={a.id}>{a.name} · {a.email}</option>)}</select></label><label className="text-xs text-gray-600">Student account<select value={form.studentUserId} onChange={event => setForm({ ...form, studentUserId: event.target.value })} className="block mt-1 w-full rounded-lg border px-3 py-2 text-sm"><option value="">Not linked</option>{accounts.students.map(a => <option key={a.id} value={a.id}>{a.name} · {a.email}</option>)}</select></label><div className="flex items-end gap-2"><button disabled={busy} className="rounded-lg bg-indigo-600 text-white px-4 py-2 text-sm disabled:opacity-50">Save</button>{editing && <button type="button" onClick={() => { setEditing(null); setForm(empty) }} className="rounded-lg border px-4 py-2 text-sm">Cancel</button>}</div></form></section>
    {message && <p role="status" className="mb-4 text-sm text-amber-700">{message}</p>}
    <section className="card overflow-hidden"><div className="p-5 flex flex-wrap gap-3 items-end justify-between"><h2 className="font-semibold text-navy-900">Allocations</h2><div className="flex flex-wrap gap-2"><input aria-label="Search allocations" placeholder="Roll, student, group or guide" value={query} onChange={e => setQuery(e.target.value)} className="rounded-lg border px-3 py-2 text-sm" /><select aria-label="Division" value={division} onChange={e => setDivision(e.target.value)} className="rounded-lg border px-3 py-2 text-sm"><option value="">All divisions</option>{[...new Set(records.map(r => r.division))].sort().map(v => <option key={v}>{v}</option>)}</select><select aria-label="Academic year" value={year} onChange={e => setYear(e.target.value)} className="rounded-lg border px-3 py-2 text-sm"><option value="">All years</option>{[...new Set(records.map(r => r.academicYear))].sort().map(v => <option key={v}>{v}</option>)}</select><button type="button" onClick={() => downloadCsv(filtered)} className="rounded-lg border px-3 py-2 text-sm">Export CSV</button></div></div><div className="overflow-x-auto"><table className="w-full text-sm"><thead className="bg-gray-50"><tr>{['Roll Number','Student Name','Division','Branch','Group','Faculty Guide','Academic Year','Actions'].map(h => <th key={h} className="p-3 text-left whitespace-nowrap">{h}</th>)}</tr></thead><tbody>{filtered.map(r => <tr key={r.id} className="border-t"><td className="p-3">{r.rollNumber}</td><td className="p-3">{r.studentName}</td><td className="p-3">{r.division}</td><td className="p-3">{r.branch}</td><td className="p-3">{r.groupNumber}</td><td className="p-3">{r.facultyGuideName}</td><td className="p-3">{r.academicYear}</td><td className="p-3 whitespace-nowrap"><button className="text-indigo-600 mr-3" onClick={() => { setEditing(r.id); setForm({ ...r, facultyGuideId: r.facultyGuideId || '', studentUserId: r.studentUserId || '' }); window.scrollTo({ top: 0, behavior: 'smooth' }) }}>Edit</button><button className="text-indigo-600 mr-3" onClick={() => changeGuide(r)}>Group guide</button><button className="text-red-600" onClick={() => remove(r.id)}>Delete</button></td></tr>)}</tbody></table></div></section>
  </DashboardLayout>
}
