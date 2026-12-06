import { useEffect, useMemo, useState } from 'react'
import { Link, useSearchParams } from 'react-router-dom'
import { Search, UploadCloud } from 'lucide-react'
import DashboardLayout from '../../components/layout/DashboardLayout'
import { ErrorNotice, LoadingSkeleton, PageHeader, ProjectTable } from '../../components/portal/PortalUI'
import { fetchProjectEvaluation, fetchProjectsWithSubmissionTypes } from '../../services/api'

export default function PortalProjects({ role }) {
  const [params, setParams] = useSearchParams()
  const [projects, setProjects] = useState([])
  const [status, setStatus] = useState('all')
  const [year, setYear] = useState('all')
  const [department, setDepartment] = useState('all')
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState('')
  useEffect(() => {
    let live = true
    fetchProjectsWithSubmissionTypes().then(async items => {
      if (role !== 'student') return items
      return Promise.all(items.map(async project => {
        try {
          const evaluation = await fetchProjectEvaluation(project.id)
          return { ...project, aiEvaluation: evaluation.status === 'APPROVED'
            ? { overallScore: evaluation.totalMarks, maximumMarks: evaluation.maximumMarks } : undefined }
        } catch { return { ...project, aiEvaluation: undefined } }
      }))
    }).then(items => live && setProjects(items)).catch(e => live && setError(e.message)).finally(() => live && setLoading(false))
    return () => { live = false }
  }, [role])
  const query = params.get('q') || ''
  const shown = useMemo(() => projects.filter(p =>
    (status === 'all' || p.status === status) && (year === 'all' || p.academicYear === year)
    && (department === 'all' || (p.department || 'Not specified') === department)
    && `${p.title} ${p.studentName || ''} ${p.team_name || ''} ${p.id}`.toLowerCase().includes(query.toLowerCase())), [projects, query, status, year, department])
  const title = role === 'student' ? 'My projects' : role === 'faculty' ? 'Assigned projects' : 'Project management'
  return <DashboardLayout><PageHeader eyebrow={`${role} workspace`} title={title} description={role === 'student' ? 'Find your submissions and follow their evaluation progress.' : 'Search, filter and open registered project workflows.'} action={role === 'student' && <Link to="/student/submit" className="btn-primary inline-flex items-center gap-2 text-sm"><UploadCloud size={17} />New project</Link>} />
    <ErrorNotice message={error} onRetry={() => window.location.reload()} />
    <div className="card mb-6 grid gap-3 p-4 sm:grid-cols-2 lg:grid-cols-4"><label className="relative"><Search size={17} className="absolute left-3 top-1/2 -translate-y-1/2 text-[#94A3B8]" /><input aria-label="Search projects" placeholder="Title, student or ID" value={query} onChange={e => setParams(e.target.value ? { q: e.target.value } : {})} className="input-field !py-2.5 !pl-10 text-sm" /></label><select aria-label="Filter status" value={status} onChange={e => setStatus(e.target.value)} className="input-field !py-2.5 text-sm"><option value="all">All statuses</option>{['submitted','under-review','evaluated','approved'].map(item => <option key={item} value={item}>{item.replace('-', ' ')}</option>)}</select><select aria-label="Filter academic year" value={year} onChange={e => setYear(e.target.value)} className="input-field !py-2.5 text-sm"><option value="all">All academic years</option>{[...new Set(projects.map(p => p.academicYear).filter(Boolean))].sort().map(item => <option key={item}>{item}</option>)}</select><select aria-label="Filter department" value={department} onChange={e => setDepartment(e.target.value)} className="input-field !py-2.5 text-sm"><option value="all">All departments</option>{[...new Set(projects.map(p => p.department || 'Not specified'))].sort().map(item => <option key={item}>{item}</option>)}</select></div>
    {loading ? <LoadingSkeleton /> : <ProjectTable projects={shown} role={role} title={`${shown.length} ${shown.length === 1 ? 'project' : 'projects'}`} emptyAction={role === 'student' && !projects.length ? <Link to="/student/submit" className="btn-primary text-sm">Submit a project</Link> : undefined} />}
  </DashboardLayout>
}
