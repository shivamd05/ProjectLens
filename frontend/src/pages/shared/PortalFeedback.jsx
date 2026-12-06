import { useEffect, useState } from 'react'
import { Link } from 'react-router-dom'
import { MessageSquareText } from 'lucide-react'
import DashboardLayout from '../../components/layout/DashboardLayout'
import { EmptyState, ErrorNotice, LoadingSkeleton, PageHeader } from '../../components/portal/PortalUI'
import { fetchProjectEvaluation, fetchProjectReviews, fetchProjects } from '../../services/api'

export default function PortalFeedback({ role }) {
  const [records, setRecords] = useState([])
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState('')
  useEffect(() => {
    let live = true
    fetchProjects().then(async projects => {
      const results = await Promise.all(projects.map(async project => {
        const [reviews, evaluation] = await Promise.allSettled([fetchProjectReviews(project.id), fetchProjectEvaluation(project.id)])
        return { project, reviews: reviews.status === 'fulfilled' ? reviews.value : [], evaluation: evaluation.status === 'fulfilled' ? evaluation.value : null }
      }))
      if (live) setRecords(results)
    }).catch(e => live && setError(e.message)).finally(() => live && setLoading(false))
    return () => { live = false }
  }, [role])
  const withFeedback = records.filter(({ reviews, evaluation }) => reviews.some(stage => stage.feedback) || evaluation?.overallFeedback)
  return <DashboardLayout><PageHeader eyebrow={`${role} workspace`} title="Feedback" description="Faculty comments and available AI feedback for your projects." /><ErrorNotice message={error} onRetry={() => window.location.reload()} />
    {loading ? <LoadingSkeleton /> : withFeedback.length ? <div className="grid gap-5 lg:grid-cols-2">{withFeedback.map(({ project, reviews, evaluation }) => <section key={project.id} className="card p-6"><div className="mb-4 flex items-start justify-between gap-3"><div><p className="text-xs font-bold uppercase tracking-wider text-[#7547E8]">{project.studentName || 'Project feedback'}</p><h2 className="mt-1 font-semibold text-[#172554]">{project.title}</h2></div><Link to={`/${role}/projects/${project.id}`} className="shrink-0 text-xs font-semibold text-[#315BDB]">View details →</Link></div>{reviews.filter(stage => stage.feedback).map(stage => <div key={stage.id} className="mb-3 rounded-xl bg-[#F8F9FF] p-4"><p className="text-xs font-semibold text-[#315BDB]">{stage.name} · {stage.marksObtained} / {stage.maxMarks}</p><p className="mt-1 text-sm leading-6 text-[#64748B]">{stage.feedback}</p></div>)}{evaluation?.overallFeedback && <div className="rounded-xl border border-violet-100 bg-violet-50/50 p-4"><p className="text-xs font-semibold text-[#7547E8]">{role === 'student' ? 'Faculty-approved AI feedback' : 'AI recommendation'}</p><p className="mt-1 text-sm leading-6 text-[#64748B]">{evaluation.overallFeedback}</p>{evaluation.details?.filter(item => item.improvementSuggestions).slice(0, 2).map(item => <p key={item.criterionId} className="mt-2 text-xs text-[#64748B]"><strong>{item.criterionName}:</strong> {item.improvementSuggestions}</p>)}</div>}</section>)}</div> : <section className="card"><EmptyState icon={MessageSquareText} title="No feedback available yet" description="Faculty comments and approved evaluations will appear after review." /></section>}
  </DashboardLayout>
}
