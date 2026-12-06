import { useEffect, useState } from 'react'
import { Link } from 'react-router-dom'
import { ArrowRight, BookOpenCheck, FileText, GraduationCap, Plus, Users } from 'lucide-react'
import DashboardLayout from '../../components/layout/DashboardLayout'
import { EmptyState, ErrorNotice, LoadingSkeleton, PageHeader, ProjectTable, StatCard } from '../../components/portal/PortalUI'
import { fetchAllocationAccounts, fetchAllocations, fetchProjectsWithSubmissionTypes } from '../../services/api'

export default function AdminDashboard() {
  const [projects, setProjects] = useState([])
  const [accounts, setAccounts] = useState({ students: [], faculty: [] })
  const [allocations, setAllocations] = useState([])
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState('')
  useEffect(() => {
    let live = true
    Promise.all([fetchProjectsWithSubmissionTypes(), fetchAllocationAccounts(), fetchAllocations()]).then(([items, users, records]) => {
      if (live) { setProjects(items); setAccounts(users); setAllocations(records) }
    }).catch(e => live && setError(e.message)).finally(() => live && setLoading(false))
    return () => { live = false }
  }, [])
  const approved = projects.filter(project => project.status === 'approved').length
  const evaluated = projects.filter(project => project.aiEvaluation?.overallScore != null).length
  const statuses = ['submitted', 'under-review', 'evaluated', 'approved']
  const departments = Object.entries(projects.reduce((out, project) => { const name = project.department || 'Not specified'; out[name] = (out[name] || 0) + 1; return out }, {})).sort((a, b) => b[1] - a[1])
  return <DashboardLayout>
    <PageHeader eyebrow="System overview" title="Welcome back, Administrator!" description="Monitor projects, guide allocation and evaluation activity across ProjectLens." action={<Link to="/admin/users" className="btn-primary inline-flex items-center gap-2 text-sm"><Plus size={17} />Manage users</Link>} />
    <div className="mb-7 flex flex-wrap items-center justify-between gap-4 rounded-[22px] bg-gradient-to-r from-[#101B49] via-[#315BDB] to-[#7547E8] p-6 text-white shadow-xl shadow-indigo-900/10 sm:p-8"><div><p className="text-xs font-bold uppercase tracking-[.2em] text-indigo-100">Academic operations</p><h2 className="mt-2 text-xl font-semibold sm:text-2xl">A clear view of your entire evaluation cycle.</h2><p className="mt-2 text-sm text-indigo-100">Keep groups, rubrics and faculty approvals organized in one workspace.</p></div><Link to="/admin/analytics" className="inline-flex items-center gap-2 rounded-xl bg-white/15 px-4 py-2 text-sm font-semibold hover:bg-white/25">Open analytics <ArrowRight size={16} /></Link></div>
    <ErrorNotice message={error} onRetry={() => window.location.reload()} />
    {loading ? <LoadingSkeleton /> : <>
      <div className="mb-7 grid gap-4 sm:grid-cols-2 xl:grid-cols-4"><StatCard label="Total Students" value={accounts.students.length} icon={GraduationCap} detail={`${allocations.length} allocation records`} /><StatCard label="Total Faculty" value={accounts.faculty.length} icon={Users} tone="violet" /><StatCard label="Total Projects" value={projects.length} icon={FileText} tone="blue" /><StatCard label="AI Evaluations" value={evaluated} icon={BookOpenCheck} tone="green" detail={`${approved} approved projects`} /></div>
      <div className="mb-7 grid gap-6 xl:grid-cols-2"><section className="card p-6"><div className="mb-5 flex items-center justify-between"><h2 className="font-semibold text-[#172554]">Projects by status</h2><Link to="/admin/projects" className="text-sm font-semibold text-[#315BDB]">View projects →</Link></div>{statuses.map((status, i) => { const count = projects.filter(project => project.status === status).length; const percent = projects.length ? Math.round(count / projects.length * 100) : 0; return <div key={status} className="mb-4 last:mb-0"><div className="mb-1.5 flex justify-between text-sm"><span className="capitalize text-[#64748B]">{status.replace('-', ' ')}</span><span className="font-semibold text-[#172554]">{count} · {percent}%</span></div><div className="h-2 overflow-hidden rounded-full bg-[#EEF1FF]"><div className={`h-full rounded-full ${['bg-[#315BDB]', 'bg-[#F59E0B]', 'bg-[#7547E8]', 'bg-[#10B981]'][i]}`} style={{ width: `${percent}%` }} /></div></div> })}</section><section className="card p-6"><div className="mb-5 flex items-center justify-between"><h2 className="font-semibold text-[#172554]">Department activity</h2><Link to="/admin/analytics" className="text-sm font-semibold text-[#315BDB]">Full analytics →</Link></div>{departments.length ? departments.slice(0, 5).map(([name, count]) => <div key={name} className="mb-3 flex items-center justify-between rounded-xl bg-[#F8F9FF] px-4 py-3 text-sm"><span className="text-[#64748B]">{name}</span><strong className="text-[#172554]">{count} projects</strong></div>) : <EmptyState title="No department data yet" />}</section></div>
      <ProjectTable projects={projects} role="admin" title="Recent projects" limit={6} />
      <div className="mt-7 grid gap-4 sm:grid-cols-3"><Link to="/admin/allocations" className="card flex items-center justify-between p-5 text-sm font-semibold text-[#172554] hover:text-[#315BDB]">Student & group allocation <ArrowRight size={17} /></Link><Link to="/admin/rubrics" className="card flex items-center justify-between p-5 text-sm font-semibold text-[#172554] hover:text-[#315BDB]">Manage rubrics <ArrowRight size={17} /></Link><Link to="/admin/settings" className="card flex items-center justify-between p-5 text-sm font-semibold text-[#172554] hover:text-[#315BDB]">Import projects <ArrowRight size={17} /></Link></div>
    </>}
  </DashboardLayout>
}
