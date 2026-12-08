import { useEffect, useState } from 'react'
import DashboardLayout from '../../components/layout/DashboardLayout'
import { EmptyState, ErrorNotice, LoadingSkeleton, PageHeader } from '../../components/portal/PortalUI'
import { decideStudentApproval, fetchStudentApprovals } from '../../services/api'
import { useToast } from '../../contexts/ToastContext'

export default function StudentApprovals() {
  const [requests, setRequests] = useState([])
  const [loading, setLoading] = useState(true)
  const [busy, setBusy] = useState(null)
  const [error, setError] = useState('')
  const { addToast } = useToast()
  const refresh = async () => {
    setError('')
    try { setRequests(await fetchStudentApprovals()) }
    catch (e) { setError(e.message) }
    finally { setLoading(false) }
  }
  useEffect(() => { refresh() }, [])
  const decide = async (id, decision) => {
    setBusy(id)
    try {
      const result = await decideStudentApproval(id, decision)
      setRequests(current => current.map(item => item.id === id ? result : item))
      addToast(`Student group membership ${decision === 'approve' ? 'approved' : 'rejected'}`, 'success')
    } catch (e) { addToast(e.message, 'error'); await refresh() }
    finally { setBusy(null) }
  }
  return <DashboardLayout>
    <PageHeader eyebrow="Faculty workspace" title="Student approvals" description="Review students assigned to your official groups. Approving lets a student submit a project for that group." />
    <ErrorNotice message={error} onRetry={refresh} />
    {loading ? <LoadingSkeleton /> : error ? <p className="text-sm text-[#64748B]">Student requests will load after the backend is updated and running.</p> : requests.length ? <div className="space-y-4">
      {requests.map(item => <section key={item.id} className="card flex flex-wrap items-center justify-between gap-4 p-5">
        <div><h2 className="font-semibold text-[#172554]">{item.studentName}</h2><p className="text-sm text-[#64748B]">{item.studentEmail} · {item.rollNumber}</p><p className="mt-1 text-sm text-[#172554]">{item.academicYear} · Division {item.division} · Group {item.groupNumber}</p><p className="mt-1 text-sm text-[#64748B]">Official allocation name: <span className="font-medium text-[#172554]">{item.officialStudentName}</span></p>{item.nameMatchesAllocation === false && <p role="alert" className="mt-1 text-sm font-semibold text-amber-700">Names differ. Verify the roll number and student identity before approving.</p>}<p className="mt-1 text-xs font-semibold text-[#7547E8]">{item.status}</p></div>
        {item.status === 'PENDING' && <div className="flex gap-2"><button type="button" disabled={busy === item.id} onClick={() => decide(item.id, 'approve')} className="btn-primary text-sm disabled:opacity-60">Approve</button><button type="button" disabled={busy === item.id} onClick={() => decide(item.id, 'reject')} className="rounded-xl border border-red-200 px-4 py-2 text-sm font-semibold text-red-700 disabled:opacity-60">Reject</button></div>}
      </section>)}
    </div> : <EmptyState title="No student approvals yet" description="New student signup requests for your assigned groups will appear here." />}
  </DashboardLayout>
}
