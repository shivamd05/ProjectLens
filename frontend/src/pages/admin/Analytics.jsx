import { useEffect, useMemo, useState } from 'react'
import { BarChart3, CheckCircle2, FileArchive, FileText } from 'lucide-react'
import DashboardLayout from '../../components/layout/DashboardLayout'
import { EmptyState, ErrorNotice, LoadingSkeleton, PageHeader, StatCard } from '../../components/portal/PortalUI'
import { fetchProjects } from '../../services/api'

function Bars({ title, rows, total }) {
  return <section className="card p-6"><h2 className="mb-5 font-semibold text-[#172554]">{title}</h2>{rows.length ? rows.map(([label, count]) => <div key={label} className="mb-4 last:mb-0"><div className="mb-1.5 flex justify-between gap-3 text-sm"><span className="truncate text-[#64748B]">{label}</span><strong className="text-[#172554]">{count}</strong></div><div className="h-2 overflow-hidden rounded-full bg-[#EEF1FF]"><div className="h-full rounded-full bg-gradient-to-r from-[#315BDB] to-[#7547E8]" style={{ width: `${total ? Math.max(3, count / total * 100) : 0}%` }} /></div></div>) : <EmptyState title="No data yet" />}</section>
}
export default function AdminAnalytics() {
  const [projects, setProjects] = useState([])
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState('')
  useEffect(() => { fetchProjects().then(setProjects).catch(e => setError(e.message)).finally(() => setLoading(false)) }, [])
  const countBy = key => Object.entries(projects.reduce((map, project) => { const value = key(project) || 'Unknown'; map[value] = (map[value] || 0) + 1; return map }, {})).sort((a,b) => b[1] - a[1])
  const months = useMemo(() => countBy(p => p.submittedAt && !Number.isNaN(new Date(p.submittedAt).getTime()) ? new Date(p.submittedAt).toLocaleDateString(undefined, { month: 'short', year: 'numeric' }) : 'Date unavailable'), [projects])
  const types = countBy(p => (p.file_type || p.submission_type || 'Unknown').toUpperCase())
  const departments = countBy(p => p.department || 'Not specified')
  const statuses = countBy(p => p.status?.replace('-', ' '))
  return <DashboardLayout><PageHeader eyebrow="Administration" title="System analytics" description="Live project and evaluation summaries from your ProjectLens records." /><ErrorNotice message={error} onRetry={() => window.location.reload()} />
    {loading ? <LoadingSkeleton /> : <><div className="mb-6 grid gap-4 sm:grid-cols-2 xl:grid-cols-4"><StatCard label="Projects" value={projects.length} icon={FileText} /><StatCard label="PDF submissions" value={types.find(([type]) => type === 'PDF')?.[1] || 0} icon={FileText} tone="violet" /><StatCard label="ZIP submissions" value={types.find(([type]) => type === 'ZIP')?.[1] || 0} icon={FileArchive} tone="orange" /><StatCard label="Approved projects" value={projects.filter(p => p.status === 'approved').length} icon={CheckCircle2} tone="green" /></div><div className="grid gap-6 lg:grid-cols-2"><Bars title="Project submissions over time" rows={months} total={projects.length} /><Bars title="PDF vs ZIP distribution" rows={types} total={projects.length} /><Bars title="Evaluation status" rows={statuses} total={projects.length} /><Bars title="Department statistics" rows={departments} total={projects.length} /></div><p className="mt-5 text-xs text-[#64748B]">Detailed user activity and evaluation completion trends require additional backend reporting endpoints.</p></>}
  </DashboardLayout>
}
