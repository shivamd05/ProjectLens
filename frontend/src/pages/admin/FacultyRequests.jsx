import { useEffect, useMemo, useState } from 'react'
import { CheckCircle2, Search, UserRoundCheck, XCircle } from 'lucide-react'
import DashboardLayout from '../../components/layout/DashboardLayout'
import { EmptyState, ErrorNotice, LoadingSkeleton, PageHeader, StatCard } from '../../components/portal/PortalUI'
import { decideFacultyAccountRequest, fetchFacultyAccountRequests } from '../../services/api'

export default function FacultyRequests() {
  const [records, setRecords] = useState([])
  const [loading, setLoading] = useState(true)
  const [busy, setBusy] = useState('')
  const [query, setQuery] = useState('')
  const [status, setStatus] = useState('all')
  const [error, setError] = useState('')
  const [message, setMessage] = useState('')
  useEffect(() => { fetchFacultyAccountRequests().then(setRecords).catch(failure => setError(failure.message)).finally(() => setLoading(false)) }, [])
  const shown = useMemo(() => records.filter(row => (status === 'all' || row.status === status)
    && `${row.name} ${row.email} ${row.department}`.toLowerCase().includes(query.toLowerCase())), [records, status, query])
  const decide = async (record, decision) => {
    const action = decision === 'approve' ? 'approve' : 'reject'
    if (!window.confirm(`${action === 'approve' ? 'Approve' : 'Reject'} faculty account request from ${record.name} (${record.email})?`)) return
    setBusy(record.id); setError(''); setMessage('')
    try {
      const updated = await decideFacultyAccountRequest(record.id, action)
      setRecords(previous => previous.map(row => row.id === record.id ? updated : row))
      setMessage(`${updated.name}'s faculty request was ${updated.status.toLowerCase()} successfully.`)
    } catch (failure) { setError(failure.message) }
    finally { setBusy('') }
  }
  return <DashboardLayout><PageHeader eyebrow="Administration" title="Faculty approvals" description="Approve or reject faculty signup requests. Approved faculty can sign in with the password they chose." /><ErrorNotice message={error} onRetry={() => window.location.reload()} />{message && <p role="status" className="mb-5 rounded-xl border border-emerald-200 bg-emerald-50 p-3 text-sm text-emerald-700">{message}</p>}
    <div className="mb-6 grid gap-4 sm:grid-cols-3"><StatCard label="Pending requests" value={records.filter(row => row.status === 'PENDING').length} icon={UserRoundCheck} tone="orange" /><StatCard label="Approved" value={records.filter(row => row.status === 'APPROVED').length} icon={CheckCircle2} tone="green" /><StatCard label="Rejected" value={records.filter(row => row.status === 'REJECTED').length} icon={XCircle} tone="violet" /></div>
    <div className="card mb-5 flex flex-wrap gap-3 p-4"><label className="relative min-w-48 flex-1"><Search size={17} className="absolute left-3 top-1/2 -translate-y-1/2 text-[#94A3B8]" /><input aria-label="Search faculty requests" placeholder="Search name, email or department" value={query} onChange={event => setQuery(event.target.value)} className="input-field !py-2.5 !pl-10 text-sm" /></label><select aria-label="Filter faculty request status" value={status} onChange={event => setStatus(event.target.value)} className="input-field !w-auto !py-2.5 text-sm"><option value="all">All requests</option><option value="PENDING">Pending</option><option value="APPROVED">Approved</option><option value="REJECTED">Rejected</option></select></div>
    {loading ? <LoadingSkeleton /> : shown.length ? <section className="card overflow-hidden"><div className="overflow-x-auto"><table className="portal-table"><thead><tr><th>Faculty name</th><th>Email</th><th>Department</th><th>Requested</th><th>Status</th><th>Decision</th></tr></thead><tbody>{shown.map(row => <tr key={row.id}><td className="font-semibold">{row.name}</td><td>{row.email}</td><td>{row.department}</td><td>{new Date(row.requestedAt).toLocaleString()}</td><td><span className={`rounded-full px-3 py-1 text-xs font-semibold ${row.status === 'APPROVED' ? 'bg-emerald-50 text-emerald-700' : row.status === 'REJECTED' ? 'bg-red-50 text-red-700' : 'bg-amber-50 text-amber-700'}`}>{row.status}</span></td><td>{row.status === 'PENDING' ? <div className="flex gap-2"><button type="button" disabled={busy !== ''} onClick={() => decide(row, 'approve')} className="rounded-lg bg-emerald-600 px-3 py-2 text-xs font-semibold text-white disabled:opacity-50">{busy === row.id ? 'Working…' : 'Approve'}</button><button type="button" disabled={busy !== ''} onClick={() => decide(row, 'reject')} className="rounded-lg border border-red-200 px-3 py-2 text-xs font-semibold text-red-700 disabled:opacity-50">Reject</button></div> : <span className="text-xs text-[#64748B]">{row.decidedAt ? new Date(row.decidedAt).toLocaleString() : 'Decided'}</span>}</td></tr>)}</tbody></table></div></section> : <section className="card"><EmptyState icon={UserRoundCheck} title="No faculty requests found" description="New faculty signup requests will appear here for administrator review." /></section>}
  </DashboardLayout>
}
