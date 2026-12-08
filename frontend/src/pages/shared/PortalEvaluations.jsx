import { useEffect, useMemo, useState } from 'react'
import { Link } from 'react-router-dom'
import { BrainCircuit, Search } from 'lucide-react'
import DashboardLayout from '../../components/layout/DashboardLayout'
import { EmptyState, ErrorNotice, LoadingSkeleton, PageHeader, StatusBadge } from '../../components/portal/PortalUI'
import { fetchProjectEvaluation, fetchProjectReviewSummary, fetchProjects } from '../../services/api'

export default function PortalEvaluations({ role }) {
  const [records, setRecords] = useState([])
  const [query, setQuery] = useState('')
  const [status, setStatus] = useState('all')
  const [year, setYear] = useState('all')
  const [division, setDivision] = useState('all')
  const [reviewStatus, setReviewStatus] = useState('all')
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState('')
  useEffect(() => {
    let live = true
    fetchProjects().then(async projects => {
      const results = await Promise.all(projects.map(async project => {
        const [evaluation, reviews] = await Promise.allSettled([fetchProjectEvaluation(project.id), fetchProjectReviewSummary(project.id)])
        return { project, evaluation: evaluation.status === 'fulfilled' ? evaluation.value : null,
          reviews: reviews.status === 'fulfilled' ? reviews.value : null }
      }))
      if (live) setRecords(results)
    }).catch(e => live && setError(e.message)).finally(() => live && setLoading(false))
    return () => { live = false }
  }, [role])
  const years = useMemo(() => [...new Set(records.map(({ project }) => project.academicYear).filter(Boolean))].sort().reverse(), [records])
  const divisions = useMemo(() => [...new Set(records.map(({ project }) => project.division).filter(Boolean))].sort(), [records])
  const shown = useMemo(() => records.filter(({ project, evaluation, reviews }) =>
    `${project.title} ${project.studentName || ''} ${project.group_number || ''}`.toLowerCase().includes(query.toLowerCase())
    && (status === 'all' || (evaluation?.status || 'PENDING') === status)
    && (year === 'all' || project.academicYear === year)
    && (division === 'all' || project.division === division)
    && (reviewStatus === 'all' || (reviews?.completed ? 'complete' : 'incomplete') === reviewStatus)),
  [records, query, status, year, division, reviewStatus])
  return <DashboardLayout><PageHeader eyebrow={`${role} workspace`} title={role === 'faculty' ? 'AI evaluation review' : 'Latest evaluations'} description={role === 'student' ? 'Faculty-approved results from your project submissions.' : 'Inspect rubric recommendations and open the full project workflow.'} />
    <ErrorNotice message={error} onRetry={() => window.location.reload()} />
    <div className="card mb-6 flex flex-wrap gap-3 p-4"><label className="relative min-w-48 flex-1"><Search size={17} className="absolute left-3 top-1/2 -translate-y-1/2 text-[#94A3B8]" /><input aria-label="Search evaluations" placeholder="Search project, student or group" value={query} onChange={e => setQuery(e.target.value)} className="input-field !py-2.5 !pl-10 text-sm" /></label><select aria-label="Filter evaluation status" value={status} onChange={e => setStatus(e.target.value)} className="input-field !w-auto !py-2.5 text-sm"><option value="all">All statuses</option><option value="PENDING">Pending</option><option value="COMPLETED">Awaiting approval</option><option value="APPROVED">Approved</option><option value="REJECTED">Rejected</option></select>{role === 'admin' && <><select aria-label="Filter academic year" value={year} onChange={e => setYear(e.target.value)} className="input-field !w-auto !py-2.5 text-sm"><option value="all">All years</option>{years.map(value => <option key={value}>{value}</option>)}</select><select aria-label="Filter division" value={division} onChange={e => setDivision(e.target.value)} className="input-field !w-auto !py-2.5 text-sm"><option value="all">All divisions</option>{divisions.map(value => <option key={value}>{value}</option>)}</select><select aria-label="Filter group review completion" value={reviewStatus} onChange={e => setReviewStatus(e.target.value)} className="input-field !w-auto !py-2.5 text-sm"><option value="all">All reviews</option><option value="complete">Reviews complete</option><option value="incomplete">Reviews incomplete</option></select></>}</div>
    {loading ? <LoadingSkeleton /> : shown.length ? <section className="card overflow-hidden"><div className="overflow-x-auto"><table className="portal-table"><thead><tr><th>Group / Project</th><th>Group reviews</th><th>AI rubric</th><th>Final / 100</th><th>Status</th><th>Evaluated</th><th>Action</th></tr></thead><tbody>{shown.map(({ project, evaluation, reviews }) => <tr key={project.id}><td><span className="block min-w-40 font-semibold">Group {project.group_number || '—'} · {project.title}</span><span className="text-xs text-[#64748B]">Division {project.division || '—'} · {project.academicYear || '—'} · Guide: {project.facultyGuide || '—'}</span></td><td className="font-semibold">{reviews?.completed ? `${reviews.marksObtained} / 50` : 'Incomplete'}</td><td>{evaluation ? `${evaluation.totalMarks} / ${evaluation.maximumMarks}` : '—'}</td><td className="font-semibold">{evaluation?.finalMarks ?? '—'}</td><td><StatusBadge status={evaluation?.status?.toLowerCase() || 'pending'} /></td><td>{evaluation?.evaluatedAt ? new Date(evaluation.evaluatedAt).toLocaleDateString() : '—'}</td><td><Link to={`/${role}/projects/${project.id}`} className="rounded-lg bg-[#EEF1FF] px-3 py-2 text-xs font-semibold text-[#315BDB]">{evaluation ? 'View details' : 'Open workflow'}</Link></td></tr>)}</tbody></table></div></section> : <section className="card"><EmptyState icon={BrainCircuit} title="No evaluations found" description="Available evaluation records appear here after project submission and faculty review." /></section>}
    <p className="mt-4 text-xs text-[#64748B]">The current backend exposes the latest evaluation for each project. A complete historical timeline requires a separate history endpoint.</p>
  </DashboardLayout>
}
