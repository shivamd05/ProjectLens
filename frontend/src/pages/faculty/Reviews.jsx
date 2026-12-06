import { useEffect, useState } from 'react'
import { Link } from 'react-router-dom'
import { CheckCircle2, ClipboardCheck } from 'lucide-react'
import DashboardLayout from '../../components/layout/DashboardLayout'
import { EmptyState, ErrorNotice, LoadingSkeleton, PageHeader, StatCard } from '../../components/portal/PortalUI'
import { fetchProjectReviews, fetchProjects } from '../../services/api'

export default function FacultyReviews() {
  const [items, setItems] = useState([])
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState('')
  useEffect(() => {
    let live = true
    fetchProjects().then(async projects => {
      const result = await Promise.all(projects.map(async project => ({ project, stages: await fetchProjectReviews(project.id).catch(() => []) })))
      if (live) setItems(result)
    }).catch(e => live && setError(e.message)).finally(() => live && setLoading(false))
    return () => { live = false }
  }, [])
  const outstanding = items.filter(item => item.stages.some(stage => !stage.completed)).length
  return <DashboardLayout><PageHeader eyebrow="Faculty workspace" title="Progress reviews" description="Project Review 1, 2 and 3 use the mark limits configured by the administrator." /><ErrorNotice message={error} onRetry={() => window.location.reload()} />
    {loading ? <LoadingSkeleton /> : <><div className="mb-6 grid gap-4 sm:grid-cols-2"><StatCard label="Projects needing reviews" value={outstanding} icon={ClipboardCheck} tone="orange" /><StatCard label="Projects with all stages complete" value={items.length - outstanding} icon={CheckCircle2} tone="green" /></div>{items.length ? <div className="grid gap-5 lg:grid-cols-2">{items.map(({ project, stages }) => <section key={project.id} className="card p-5"><div className="mb-4 flex items-start justify-between gap-3"><div><p className="text-xs text-[#7547E8]">{project.studentName || 'Student project'}</p><h2 className="mt-1 font-semibold text-[#172554]">{project.title}</h2></div><Link to={`/faculty/projects/${project.id}`} className="shrink-0 rounded-lg bg-[#EEF1FF] px-3 py-2 text-xs font-semibold text-[#315BDB]">Open reviews</Link></div>{stages.map(stage => <div key={stage.id} className="mb-2 flex items-center justify-between rounded-xl bg-[#F8F9FF] px-4 py-3 text-sm"><span className="font-medium text-[#172554]">{stage.name}</span><span className={stage.completed ? 'text-emerald-700' : 'text-amber-700'}>{stage.completed ? `${stage.marksObtained} / ${stage.maxMarks}` : `Pending · max ${stage.maxMarks}`}</span></div>)}</section>)}</div> : <section className="card"><EmptyState title="No assigned projects" description="Projects assigned to your faculty account will appear here." /></section>}</>}
  </DashboardLayout>
}
