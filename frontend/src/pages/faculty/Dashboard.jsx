import { useEffect, useState } from 'react'
import { Link } from 'react-router-dom'
import { BrainCircuit, CheckCircle2, ClipboardCheck, Clock3, FolderOpen, Users } from 'lucide-react'
import DashboardLayout from '../../components/layout/DashboardLayout'
import { EmptyState, ErrorNotice, LoadingSkeleton, PageHeader, ProjectTable, StatCard } from '../../components/portal/PortalUI'
import { useAuth } from '../../contexts/AuthContext'
import { fetchMyFacultyGroups, fetchProjectEvaluation, fetchProjectReviews, fetchProjectsWithSubmissionTypes, fetchStudentApprovals } from '../../services/api'

export default function FacultyDashboard() {
  const { user } = useAuth()
  const [projects, setProjects] = useState([])
  const [groups, setGroups] = useState([])
  const [studentApprovals, setStudentApprovals] = useState([])
  const [workflows, setWorkflows] = useState({})
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState('')
  useEffect(() => {
    let live = true
    Promise.all([fetchProjectsWithSubmissionTypes(), fetchMyFacultyGroups(), fetchStudentApprovals()]).then(async ([items, allocated, approvalRequests]) => {
      if (!live) return
      setProjects(items); setGroups(allocated); setStudentApprovals(approvalRequests)
      const results = await Promise.all(items.map(async project => {
        const [reviews, evaluation] = await Promise.allSettled([fetchProjectReviews(project.id), fetchProjectEvaluation(project.id)])
        return [project.id, { reviews: reviews.status === 'fulfilled' ? reviews.value : [], evaluation: evaluation.status === 'fulfilled' ? evaluation.value : null }]
      }))
      if (live) setWorkflows(Object.fromEntries(results))
    }).catch(e => live && setError(e.message)).finally(() => live && setLoading(false))
    return () => { live = false }
  }, [user.id])
  const pending = projects.filter(p => workflows[p.id]?.reviews?.some(stage => !stage.completed))
  const completed = projects.filter(p => workflows[p.id]?.reviews?.length && workflows[p.id].reviews.every(stage => stage.completed))
  const approvals = projects.filter(p => workflows[p.id]?.evaluation?.status === 'COMPLETED')
  const activity = projects.flatMap(project => (workflows[project.id]?.reviews || []).filter(stage => stage.completed).map(stage => ({ project, stage })))
    .sort((a, b) => new Date(b.stage.reviewDate || 0) - new Date(a.stage.reviewDate || 0)).slice(0, 4)
  const grouped = Object.values(groups.reduce((map, student) => { const key = `${student.academicYear}-${student.division}-${student.groupNumber}`; (map[key] ||= []).push(student); return map }, {}))
  return <DashboardLayout>
    <PageHeader eyebrow="Faculty workspace" title={`Welcome back, ${user.name}!`} description="Guide your teams, record progress reviews and verify AI recommendations." action={<Link to="/faculty/reviews" className="btn-primary inline-flex items-center gap-2 text-sm"><ClipboardCheck size={17} />Open review queue</Link>} />
    <div className="mb-7 rounded-[22px] bg-gradient-to-r from-[#101B49] via-[#315BDB] to-[#7547E8] p-6 text-white shadow-xl shadow-indigo-900/10 sm:p-8"><p className="text-xs font-bold uppercase tracking-[.2em] text-indigo-100">Review workbench</p><h2 className="mt-2 text-xl font-semibold sm:text-2xl">Your guidance shapes the final evaluation.</h2><p className="mt-2 max-w-xl text-sm text-indigo-100">Review each project stage, inspect evidence and retain final authority over AI recommendations.</p></div>
    <ErrorNotice message={error} onRetry={() => window.location.reload()} />
    {loading ? <LoadingSkeleton /> : <>
      <div className="mb-7 grid gap-4 sm:grid-cols-2 xl:grid-cols-4"><StatCard label="Assigned Projects" value={projects.length} icon={FolderOpen} /><StatCard label="Pending Reviews" value={pending.length} icon={Clock3} tone="orange" /><StatCard label="Completed Reviews" value={completed.length} icon={CheckCircle2} tone="green" /><StatCard label="Pending AI Approvals" value={approvals.length} icon={BrainCircuit} tone="violet" /></div>
      <ProjectTable projects={projects} role="faculty" title="Recent assigned projects" limit={5} />
      <section className="card mt-7 flex flex-wrap items-center justify-between gap-3 p-5"><div><h2 className="font-semibold text-[#172554]">Student group approvals</h2><p className="text-sm text-[#64748B]">{studentApprovals.filter(item => item.status === 'PENDING').length} pending student requests</p></div><Link to="/faculty/student-approvals" className="btn-primary text-sm">Review students</Link></section>
      <div className="mt-7 grid gap-6 xl:grid-cols-2"><section className="card p-6"><div className="mb-4 flex items-center justify-between"><h2 className="font-semibold text-[#172554]">Pending review tasks</h2><Link to="/faculty/reviews" className="text-sm font-semibold text-[#315BDB]">View all →</Link></div>{pending.length ? <div className="space-y-3">{pending.slice(0, 4).map(p => <Link key={p.id} to={`/faculty/projects/${p.id}`} className="flex items-center justify-between gap-3 rounded-xl border border-[#E4E8FA] p-3 hover:bg-[#F8F9FF]"><div><p className="text-sm font-semibold text-[#172554]">{p.title}</p><p className="text-xs text-[#64748B]">{workflows[p.id].reviews.filter(r => r.completed).length} of {workflows[p.id].reviews.length} reviews complete</p></div><ClipboardCheck size={17} className="text-[#315BDB]" /></Link>)}</div> : <EmptyState icon={CheckCircle2} title="No pending reviews" description="Projects needing stage marks will appear here." />}</section>
      <section className="card p-6"><div className="mb-4 flex items-center justify-between"><h2 className="font-semibold text-[#172554]">Awaiting AI approval</h2><Link to="/faculty/evaluations" className="text-sm font-semibold text-[#315BDB]">View all →</Link></div>{approvals.length ? <div className="space-y-3">{approvals.slice(0, 4).map(p => <Link key={p.id} to={`/faculty/projects/${p.id}`} className="flex items-center justify-between gap-3 rounded-xl border border-[#E4E8FA] p-3 hover:bg-[#F8F9FF]"><div><p className="text-sm font-semibold text-[#172554]">{p.title}</p><p className="text-xs text-[#64748B]">AI score {workflows[p.id].evaluation.totalMarks} / {workflows[p.id].evaluation.maximumMarks}</p></div><BrainCircuit size={17} className="text-[#7547E8]" /></Link>)}</div> : <EmptyState icon={BrainCircuit} title="No approvals waiting" description="Completed AI recommendations will appear here." />}</section></div>
      <div className="mt-7 grid gap-6 xl:grid-cols-2"><section className="card p-6"><h2 className="mb-4 font-semibold text-[#172554]">Recent faculty activity</h2>{activity.length ? <div className="space-y-3">{activity.map(({ project, stage }) => <div key={`${project.id}-${stage.id}`} className="border-b border-[#EEF0FA] pb-3 last:border-0"><p className="text-sm font-medium text-[#172554]">{stage.name} · {project.title}</p><p className="mt-1 text-xs text-[#64748B]">{stage.marksObtained} / {stage.maxMarks} · {stage.reviewDate ? new Date(stage.reviewDate).toLocaleDateString() : 'Saved'}</p></div>)}</div> : <EmptyState title="No review activity yet" />}</section><section className="card p-6"><h2 className="mb-4 flex items-center gap-2 font-semibold text-[#172554]"><Users size={18} className="text-[#7547E8]" />Assigned groups</h2>{grouped.length ? <div className="grid gap-3 sm:grid-cols-2">{grouped.slice(0, 6).map(rows => <div key={rows[0].id} className="rounded-xl border border-[#E4E8FA] bg-[#F9FAFF] p-4"><p className="font-semibold text-[#172554]">Division {rows[0].division} · Group {rows[0].groupNumber}</p><p className="mt-1 text-xs text-[#64748B]">{rows[0].academicYear}</p><p className="mt-2 text-xs leading-5 text-[#64748B]">{rows.map(row => row.studentName).join(', ')}</p></div>)}</div> : <EmptyState icon={Users} title="No linked groups yet" description="Official groups appear after allocations are imported and linked to your faculty account." />}</section></div>
    </>}
  </DashboardLayout>
}
