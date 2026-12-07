import { useEffect, useState } from 'react'
import { Link } from 'react-router-dom'
import { ArrowRight, BarChart3, CheckCircle2, Clock3, FileText, Sparkles, UploadCloud } from 'lucide-react'
import DashboardLayout from '../../components/layout/DashboardLayout'
import { EmptyState, ErrorNotice, LoadingSkeleton, PageHeader, ProjectTable, StatCard } from '../../components/portal/PortalUI'
import { useAuth } from '../../contexts/AuthContext'
import { fetchMyAllocation, fetchProjectEvaluation, fetchProjectReviews, fetchProjectsWithSubmissionTypes } from '../../services/api'

export default function StudentDashboard() {
  const { user } = useAuth()
  const [projects, setProjects] = useState([])
  const [allocations, setAllocations] = useState([])
  const [reviews, setReviews] = useState([])
  const [evaluation, setEvaluation] = useState(null)
  const [evaluations, setEvaluations] = useState([])
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState('')
  useEffect(() => {
    let live = true
    Promise.all([fetchProjectsWithSubmissionTypes(), fetchMyAllocation()]).then(async ([list, assigned]) => {
      if (!live) return
      setAllocations(assigned)
      const [stages, ...results] = await Promise.allSettled([
        list[0] ? fetchProjectReviews(list[0].id) : Promise.resolve([]),
        ...list.map(project => fetchProjectEvaluation(project.id)),
      ])
      if (live) {
        const available = results.map((result, index) => result.status === 'fulfilled' ? { projectId: list[index].id, ...result.value } : null).filter(Boolean)
        setReviews(stages.status === 'fulfilled' ? stages.value : [])
        setEvaluations(available)
        setEvaluation(available[0] || null)
        setProjects(list.map(project => {
          const result = available.find(item => item.projectId === project.id && item.status === 'APPROVED')
          return { ...project, aiEvaluation: result ? { overallScore: result.totalMarks, maximumMarks: result.maximumMarks } : undefined }
        }))
      }
    }).catch(e => live && setError(e.message)).finally(() => live && setLoading(false))
    return () => { live = false }
  }, [user.id])
  const scores = evaluations.filter(result => result.status === 'APPROVED' && Number(result.maximumMarks) > 0)
    .map(result => Number(result.totalMarks) / Number(result.maximumMarks) * 100)
  const average = scores.length ? `${Math.round(scores.reduce((sum, value) => sum + value, 0) / scores.length)}%` : '—'
  const latest = projects[0]
  return <DashboardLayout>
    <PageHeader eyebrow="Student workspace" title={`Welcome back, ${user.name?.split(' ')[0] || 'Student'}!`} description="Track your projects, view evaluations and get AI-powered feedback." action={<Link to="/student/submit" className="btn-primary inline-flex items-center gap-2 text-sm"><UploadCloud size={18} />Submit New Project</Link>} />
    <div className="relative mb-7 overflow-hidden rounded-[22px] bg-gradient-to-r from-[#101B49] via-[#315BDB] to-[#7547E8] p-6 text-white shadow-xl shadow-indigo-900/10 sm:p-8"><div className="relative z-10"><p className="text-xs font-bold uppercase tracking-[.2em] text-indigo-100">Your academic journey</p><h2 className="mt-2 text-xl font-semibold sm:text-2xl">Every review moves your project forward.</h2><p className="mt-2 max-w-xl text-sm text-indigo-100">Follow faculty progress reviews, submit an updated report or archive, and read approved AI feedback in one place.</p><Link to="/student/projects" className="mt-5 inline-flex items-center gap-2 rounded-xl bg-white/15 px-4 py-2 text-sm font-semibold hover:bg-white/25">Explore projects <ArrowRight size={16} /></Link></div><Sparkles size={130} className="absolute -right-4 -top-4 text-white/10" /></div>
    <ErrorNotice message={error} onRetry={() => window.location.reload()} />
    {loading ? <LoadingSkeleton /> : <>
      <div className="mb-7 grid gap-4 sm:grid-cols-2 xl:grid-cols-4"><StatCard label="Total Projects" value={projects.length} icon={FileText} /><StatCard label="Under Evaluation" value={projects.filter(p => ['submitted', 'under-review', 'evaluated'].includes(p.status)).length} icon={Clock3} tone="orange" /><StatCard label="Completed Evaluations" value={evaluations.filter(result => result.status === 'APPROVED').length} icon={CheckCircle2} tone="green" /><StatCard label="Average AI Score" value={average} icon={BarChart3} tone="violet" detail="Based on approved AI results" /></div>
      {allocations.length > 0 && <section className="card mb-7 flex flex-wrap items-center justify-between gap-3 p-5"><div><p className="text-xs font-bold uppercase tracking-wider text-[#7547E8]">Official group allocation</p>{allocations.map(row => <div key={row.id} className="mt-1"><p className="text-sm font-medium text-[#172554]">{row.academicYear} · Division {row.division} · Group {row.groupNumber} · Guide {row.facultyGuideName}</p>{row.approvalStatus && <p className="text-xs text-[#64748B]">Guide approval: {row.approvalStatus.toLowerCase()}</p>}</div>)}</div><Link to="/student/profile" className="text-sm font-semibold text-[#315BDB]">View profile →</Link></section>}
      <ProjectTable projects={projects} role="student" title="Recent projects" limit={5} emptyAction={<Link to="/student/submit" className="btn-primary text-sm">Submit your first project</Link>} />
      <div className="mt-7 grid gap-6 xl:grid-cols-[1.2fr_1fr]"><section className="card p-6"><div className="mb-5 flex items-center justify-between"><h2 className="font-semibold text-[#172554]">Evaluation progress</h2>{latest && <Link to={`/student/projects/${latest.id}`} className="text-sm font-semibold text-[#315BDB]">View workflow →</Link>}</div>{reviews.length ? <div className="grid gap-3 md:grid-cols-3">{reviews.map((stage, i) => <div key={stage.id} className="rounded-2xl border border-[#E4E8FA] bg-[#F9FAFF] p-4"><span className="text-xs font-bold text-[#7547E8]">0{i + 1}</span><h3 className="mt-2 text-sm font-semibold text-[#172554]">{stage.name}</h3><p className={`mt-2 text-xs font-semibold ${stage.completed ? 'text-emerald-600' : 'text-amber-600'}`}>{stage.completed ? 'Completed' : 'Pending'}</p><p className="mt-2 text-sm text-[#172554]">{stage.completed ? `${stage.marksObtained} / ${stage.maxMarks}` : `— / ${stage.maxMarks}`}</p>{stage.feedback && <p className="mt-2 line-clamp-3 text-xs text-[#64748B]">{stage.feedback}</p>}</div>)}</div> : <EmptyState icon={Clock3} title="No review stages yet" description="Review progress appears after your first project is submitted." />}<p className="mt-4 rounded-xl bg-[#EEF1FF] p-3 text-xs text-[#315BDB]">Complete all faculty reviews and submit your final project for AI evaluation.</p></section>
      <section className="card p-6"><div className="mb-5 flex items-center gap-2"><Sparkles size={19} className="text-[#7547E8]" /><h2 className="font-semibold text-[#172554]">AI feedback preview</h2></div>{evaluation ? <><p className="text-3xl font-bold text-[#172554]">{evaluation.totalMarks}<span className="text-lg text-[#64748B]"> / {evaluation.maximumMarks}</span></p><p className="mt-1 text-xs font-semibold uppercase tracking-wider text-emerald-600">Faculty approved</p><p className="mt-4 line-clamp-5 text-sm leading-6 text-[#64748B]">{evaluation.overallFeedback}</p>{evaluation.details?.find(item => item.improvementSuggestions) && <p className="mt-3 rounded-xl bg-[#F5F6FF] p-3 text-xs text-[#64748B]"><strong className="text-[#172554]">Suggested improvement:</strong> {evaluation.details.find(item => item.improvementSuggestions).improvementSuggestions}</p>}<Link to={`/student/projects/${evaluation.projectId}`} className="mt-5 inline-flex items-center gap-2 text-sm font-semibold text-[#315BDB]">View detailed report <ArrowRight size={15} /></Link></> : <EmptyState icon={Sparkles} title="Feedback will appear here" description="Only faculty-approved AI evaluations are visible to students." />}</section></div>
    </>}
  </DashboardLayout>
}
