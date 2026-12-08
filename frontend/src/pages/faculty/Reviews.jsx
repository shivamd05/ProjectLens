import { useEffect, useMemo, useState } from 'react'
import { Link } from 'react-router-dom'
import { CheckCircle2, ClipboardCheck } from 'lucide-react'
import DashboardLayout from '../../components/layout/DashboardLayout'
import { EmptyState, ErrorNotice, LoadingSkeleton, PageHeader, StatCard } from '../../components/portal/PortalUI'
import { fetchProjectReviews, fetchProjects } from '../../services/api'

export default function FacultyReviews() {
  const [items, setItems] = useState([])
  const [filters, setFilters] = useState({ year: '', semester: '', division: '', group: '', review: '', status: '' })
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
  const stages = items[0]?.stages || []
  const options = {
    year: [...new Set(items.map(item => item.project.academicYear).filter(Boolean))],
    semester: [...new Set(items.flatMap(item => item.stages.map(stage => stage.semester)).filter(Boolean))],
    division: [...new Set(items.flatMap(item => item.stages.map(stage => stage.division)).filter(Boolean))],
    group: [...new Set(items.flatMap(item => item.stages.map(stage => String(stage.groupNumber || ''))).filter(Boolean))],
    review: stages.map(stage => String(stage.id)),
    status: ['DRAFT', 'COMPLETED', 'PENDING'],
  }
  const shown = useMemo(() => items.filter(({ project, stages: reviewStages }) => {
    const rows = filters.review ? reviewStages.filter(stage => String(stage.id) === filters.review) : reviewStages
    return (!filters.year || project.academicYear === filters.year)
      && (!filters.semester || rows.some(stage => stage.semester === filters.semester))
      && (!filters.division || rows.some(stage => stage.division === filters.division))
      && (!filters.group || rows.some(stage => String(stage.groupNumber) === filters.group))
      && (!filters.status || rows.some(stage => stage.status === filters.status))
      && rows.length > 0
  }), [items, filters])
  const outstanding = items.filter(item => item.stages.some(stage => !stage.completed)).length
  const filter = (key, label) => <label key={key} className="text-xs font-semibold text-gray-600">{label}<select value={filters[key]} onChange={event => setFilters(current => ({ ...current, [key]: event.target.value }))} className="mt-1 block w-full rounded-lg border border-gray-200 bg-white p-2 text-sm font-normal"><option value="">All</option>{options[key].map(value => <option key={value} value={value}>{key === 'review' ? stages.find(stage => String(stage.id) === value)?.name : value}</option>)}</select></label>
  return <DashboardLayout><PageHeader eyebrow="Faculty workspace" title="Group progress reviews" description="Review I (15), Review II (15), and combined Review III & IV (20) are awarded once per project group." /><ErrorNotice message={error} onRetry={() => window.location.reload()} />
    {loading ? <LoadingSkeleton /> : <><div className="mb-6 grid gap-4 sm:grid-cols-2"><StatCard label="Projects needing reviews" value={outstanding} icon={ClipboardCheck} tone="orange" /><StatCard label="Projects with all reviews complete" value={items.length - outstanding} icon={CheckCircle2} tone="green" /></div>
      <div className="card mb-5 grid gap-3 p-4 sm:grid-cols-2 lg:grid-cols-6">{filter('year', 'Academic year')}{filter('semester', 'Semester')}{filter('division', 'Division')}{filter('group', 'Group number')}{filter('review', 'Review type')}{filter('status', 'Evaluation status')}</div>
      {shown.length ? <div className="grid gap-5 lg:grid-cols-2">{shown.map(({ project, stages: reviewStages }) => <section key={project.id} className="card p-5"><div className="mb-4 flex items-start justify-between gap-3"><div><p className="text-xs text-[#7547E8]">Division {reviewStages[0]?.division || '—'} · Group {reviewStages[0]?.groupNumber || '—'} · {project.academicYear}</p><h2 className="mt-1 font-semibold text-[#172554]">{project.title}</h2><p className="mt-1 text-xs text-gray-500">Guide: {project.facultyGuide || '—'}</p></div><Link to={`/faculty/projects/${project.id}`} className="shrink-0 rounded-lg bg-[#EEF1FF] px-3 py-2 text-xs font-semibold text-[#315BDB]">Open reviews</Link></div>{reviewStages.filter(stage => !filters.review || String(stage.id) === filters.review).map(stage => <div key={stage.id} className="mb-2 flex items-center justify-between rounded-xl bg-[#F8F9FF] px-4 py-3 text-sm"><span className="font-medium text-[#172554]">{stage.name}</span><span className={stage.completed ? 'text-emerald-700' : 'text-amber-700'}>{stage.completed ? `${stage.marksObtained} / ${stage.maxMarks}` : stage.status}</span></div>)}</section>)}</div> : <section className="card"><EmptyState title="No matching groups" description="Assigned project groups matching these filters will appear here." /></section>}
    </>}
  </DashboardLayout>
}
