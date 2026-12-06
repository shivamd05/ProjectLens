import { ArrowRight, FolderOpen, LoaderCircle } from 'lucide-react'
import { Link } from 'react-router-dom'
import { formatAiScore } from '../../services/api'

export function PageHeader({ eyebrow, title, description, action }) {
  return <div className="mb-7 flex flex-wrap items-end justify-between gap-4"><div>{eyebrow && <p className="mb-1 text-xs font-bold uppercase tracking-[.18em] text-[#7547E8]">{eyebrow}</p>}<h1 className="text-2xl font-bold tracking-tight text-[#172554] sm:text-[30px]">{title}</h1>{description && <p className="mt-1.5 max-w-2xl text-sm text-[#64748B]">{description}</p>}</div>{action}</div>
}
export function StatCard({ label, value, icon: Icon, tone = 'blue', detail }) {
  const colors = { blue: 'bg-blue-50 text-[#315BDB]', violet: 'bg-violet-50 text-[#7547E8]', green: 'bg-emerald-50 text-[#10B981]', orange: 'bg-amber-50 text-[#F59E0B]' }
  return <div className="card p-5"><div className="mb-4 flex items-start justify-between"><span className={`flex h-11 w-11 items-center justify-center rounded-2xl ${colors[tone] || colors.blue}`}><Icon size={21} /></span><span className="h-1.5 w-10 rounded-full bg-gradient-to-r from-[#315BDB] to-[#7547E8] opacity-50" /></div><p className="text-3xl font-bold tracking-tight text-[#172554]">{value}</p><p className="mt-1 text-sm font-medium text-[#64748B]">{label}</p>{detail && <p className="mt-2 text-xs text-[#94A3B8]">{detail}</p>}</div>
}
export function EmptyState({ icon: Icon = FolderOpen, title, description, action }) {
  return <div className="flex flex-col items-center justify-center px-5 py-14 text-center"><span className="mb-4 flex h-14 w-14 items-center justify-center rounded-2xl bg-[#F5F6FF] text-[#7547E8]"><Icon size={26} /></span><p className="font-semibold text-[#172554]">{title}</p>{description && <p className="mt-1 max-w-sm text-sm text-[#64748B]">{description}</p>}{action && <div className="mt-5">{action}</div>}</div>
}
export function LoadingSkeleton({ rows = 4 }) {
  return <div role="status" aria-label="Loading" className="card space-y-4 p-6">{Array.from({ length: rows }, (_, i) => <div key={i} className="h-12 animate-pulse rounded-xl bg-[#EFF1FC]" />)}</div>
}
export function ErrorNotice({ message, onRetry }) {
  if (!message) return null
  return <div role="alert" className="mb-5 flex flex-wrap items-center justify-between gap-3 rounded-xl border border-red-200 bg-red-50 px-4 py-3 text-sm text-red-700"><span>{message}</span>{onRetry && <button type="button" onClick={onRetry} className="font-semibold underline">Try again</button>}</div>
}
export function StatusBadge({ status }) {
  const styles = { approved: 'bg-emerald-50 text-emerald-700', evaluated: 'bg-violet-50 text-violet-700', 'under-review': 'bg-amber-50 text-amber-700', submitted: 'bg-blue-50 text-[#315BDB]', rejected: 'bg-red-50 text-red-700' }
  return <span className={`inline-flex rounded-full px-3 py-1 text-xs font-semibold capitalize ${styles[status] || 'bg-slate-100 text-slate-600'}`}>{(status || 'pending').replaceAll('-', ' ')}</span>
}
export function ProjectTable({ projects, role, title = 'Projects', limit, emptyAction }) {
  const shown = limit ? projects.slice(0, limit) : projects
  return <section className="card overflow-hidden"><div className="flex flex-wrap items-center justify-between gap-3 border-b border-[#E4E8FA] px-5 py-4"><h2 className="font-semibold text-[#172554]">{title}</h2>{limit && <Link to={`/${role}/projects`} className="inline-flex items-center gap-1 text-sm font-semibold text-[#315BDB]">View all <ArrowRight size={15} /></Link>}</div>{shown.length ? <div className="overflow-x-auto"><table className="portal-table"><thead><tr><th>Project</th><th>{role === 'student' ? 'Faculty guide' : 'Student / team'}</th><th>Academic year</th><th>Type</th><th>Submitted</th><th>Status</th><th>AI score</th><th>Action</th></tr></thead><tbody>{shown.map(project => <tr key={project.id}><td><span className="block min-w-40 max-w-xs font-semibold">{project.title}</span><span className="block max-w-xs truncate text-xs text-[#94A3B8]">{project.id}</span>{project.description && <span className="mt-1 block max-w-xs truncate text-xs text-[#64748B]" title={project.description}>{project.description}</span>}</td><td>{role === 'student' ? project.facultyGuide || '—' : project.studentName || project.team_name || '—'}</td><td>{project.academicYear || '—'}</td><td>{(project.file_type || project.submission_type || '—').toUpperCase()}</td><td>{project.submittedAt ? new Date(project.submittedAt).toLocaleDateString() : '—'}</td><td><StatusBadge status={project.status} /></td><td className="font-semibold">{formatAiScore(project)}</td><td><Link to={`/${role}/projects/${project.id}`} className="inline-flex items-center gap-1 rounded-lg bg-[#EEF1FF] px-3 py-2 text-xs font-semibold text-[#315BDB] hover:bg-[#E2E7FF]">{role === 'faculty' ? 'Review' : 'View'} <ArrowRight size={13} /></Link></td></tr>)}</tbody></table></div> : <EmptyState title="No projects to show" description="Projects from your account will appear here." action={emptyAction} />}</section>
}
export function BusyIndicator({ label = 'Loading…' }) { return <span className="inline-flex items-center gap-2 text-sm text-[#64748B]"><LoaderCircle size={16} className="animate-spin" />{label}</span> }
