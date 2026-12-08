import { useCallback, useEffect, useState } from 'react'
import { Link, useParams } from 'react-router-dom'
import { ArrowLeft, CheckCircle2, ClipboardCheck, FileText, Sparkles, XCircle } from 'lucide-react'
import DashboardLayout from '../../components/layout/DashboardLayout'
import { useAuth } from '../../contexts/AuthContext'
import { useToast } from '../../contexts/ToastContext'
import {
  approveAiEvaluation, downloadProjectReviewSheet, fetchProjectById, fetchProjectEvaluation,
  fetchAiEvaluationScoreHistory, fetchProjectReviewHistory, fetchProjectReviews, fetchProjectSubmissions,
  rejectAiEvaluation, requestAiEvaluation, saveProjectReview, updateAiEvaluationScores,
} from '../../services/api'

export default function ProjectWorkflow() {
  const { id } = useParams()
  const { user } = useAuth()
  const { addToast } = useToast()
  const [project, setProject] = useState(null)
  const [reviews, setReviews] = useState([])
  const [activeReview, setActiveReview] = useState(null)
  const [submissions, setSubmissions] = useState([])
  const [evaluation, setEvaluation] = useState(null)
  const [loading, setLoading] = useState(true)
  const [busy, setBusy] = useState('')
  const [evaluationSeconds, setEvaluationSeconds] = useState(0)
  const [decisionFeedback, setDecisionFeedback] = useState('')

  useEffect(() => {
    if (busy !== 'evaluation') return
    setEvaluationSeconds(0)
    const timer = window.setInterval(() => setEvaluationSeconds(seconds => seconds + 1), 1000)
    return () => window.clearInterval(timer)
  }, [busy])

  const refresh = useCallback(async () => {
    const [projectResult, reviewResult, submissionResult, evaluationResult] = await Promise.allSettled([
      fetchProjectById(id), fetchProjectReviews(id), fetchProjectSubmissions(id), fetchProjectEvaluation(id),
    ])
    if (projectResult.status === 'rejected') throw projectResult.reason
    setProject(projectResult.value)
    setReviews(reviewResult.status === 'fulfilled' ? reviewResult.value : [])
    setSubmissions(submissionResult.status === 'fulfilled' ? submissionResult.value : [])
    setEvaluation(evaluationResult.status === 'fulfilled' ? evaluationResult.value : null)
  }, [id])

  useEffect(() => { refresh().catch(error => addToast(error.message, 'error')).finally(() => setLoading(false)) }, [refresh, addToast])

  const saveReview = async (stage, payload) => {
    setBusy(`review-${stage.id}`)
    try {
      await saveProjectReview(id, { reviewId: stage.id, ...payload }, stage.recordId)
      await refresh()
      addToast(`${stage.name} ${payload.status === 'DRAFT' ? 'draft saved' : 'evaluation submitted'}.`, 'success')
    } catch (error) { addToast(error.message, 'error') }
    finally { setBusy('') }
  }

  const runEvaluation = async () => {
    setBusy('evaluation')
    try { setEvaluation(await requestAiEvaluation(id)); addToast('AI rubric recommendation is ready for faculty approval.', 'success') }
    catch (error) { addToast(error.message, 'error'); await refresh().catch(() => {}) }
    finally { setBusy('') }
  }

  const decide = async approve => {
    if (!evaluation?.evaluationId) return
    setBusy(approve ? 'approve' : 'reject')
    try {
      setEvaluation(approve ? await approveAiEvaluation(evaluation.evaluationId, decisionFeedback)
        : await rejectAiEvaluation(evaluation.evaluationId, decisionFeedback))
      addToast(approve ? 'AI recommendation approved.' : 'AI recommendation rejected.', 'success')
    } catch (error) { addToast(error.message, 'error') }
    finally { setBusy('') }
  }

  const saveScores = async (aiScore, finalScore, reason) => {
    setBusy('scores')
    try {
      setEvaluation(await updateAiEvaluationScores(evaluation.evaluationId, aiScore, finalScore, reason))
      addToast('Evaluation scores saved for faculty approval.', 'success')
      return true
    } catch (error) { addToast(error.message, 'error'); return false }
    finally { setBusy('') }
  }

  const dashboardPath = user?.role === 'admin' ? '/admin/dashboard' : '/faculty/dashboard'
  const workflowSidebar = [{ icon: ClipboardCheck, label: user?.role === 'admin' ? 'Admin Dashboard' : 'Review Workbench', path: dashboardPath }]
  if (loading) return <DashboardLayout sidebarItems={workflowSidebar}><div className="py-20 text-center text-gray-500">Loading project workflow…</div></DashboardLayout>
  if (!project) return <DashboardLayout sidebarItems={workflowSidebar}><div className="py-20 text-center"><p className="mb-4">Project could not be loaded.</p><Link className="text-blue-600" to={dashboardPath}>Back to projects</Link></div></DashboardLayout>

  const selected = reviews.find(stage => stage.id === activeReview) || reviews[0]
  const complete = reviews.length === 3 && reviews.every(stage => stage.completed)
  const reviewTotal = complete ? reviews.reduce((sum, stage) => sum + Number(stage.marksObtained), 0) : null
  const evaluationForLatestSubmission = Boolean(evaluation && submissions[0] && evaluation.submissionId === submissions[0].id)
  const canEvaluate = complete && submissions.length > 0
  const canDecide = evaluationForLatestSubmission && evaluation?.status === 'COMPLETED' && evaluation?.finalMarks != null
  const canEditScores = canDecide && user?.role === 'faculty'

  return <DashboardLayout sidebarItems={workflowSidebar}>
    <Link to={dashboardPath} className="mb-5 inline-flex items-center gap-2 text-sm text-gray-500 hover:text-navy-900"><ArrowLeft className="h-4 w-4" />Back to projects</Link>
    <section className="card mb-6 p-6"><p className="text-xs font-semibold uppercase tracking-wide text-indigo-600">Group review workflow</p><h1 className="mt-1 text-2xl font-bold text-navy-900">{project.title}</h1><p className="mt-3 text-sm text-gray-600">Guide: {project.facultyGuide || '—'} · Academic year: {project.academicYear || '—'}</p></section>
    <section className="card mb-6 p-6"><h2 className="mb-4 flex items-center gap-2 text-lg font-semibold text-navy-900"><FileText className="h-5 w-5 text-indigo-600" />Project submissions</h2>{submissions.length === 0 ? <p className="text-sm text-gray-500">The group has not uploaded a final PDF or ZIP submission.</p> : <div className="space-y-2">{submissions.map(file => <div key={file.id} className="flex flex-wrap items-center justify-between gap-2 rounded-xl bg-gray-50 p-3 text-sm"><span className="font-medium text-gray-800">{file.fileName} <span className="text-gray-500">· {file.submissionType}</span></span><span className="text-xs text-gray-500">{file.status} · {file.submissionDate ? new Date(file.submissionDate).toLocaleString() : ''}</span></div>)}</div>}</section>
    <section className="card mb-6 p-6">
      <h2 className="flex items-center gap-2 text-lg font-semibold text-navy-900"><ClipboardCheck className="h-5 w-5 text-indigo-600" />Group progress reviews</h2>
      <p className="mt-1 text-sm text-gray-500">One criterion mark for the whole group. Each member receives the same completed review marks.</p>
      <div className="mt-4 flex flex-wrap gap-2" role="tablist" aria-label="Project review type">{reviews.map(stage => <button key={stage.id} type="button" role="tab" aria-selected={selected?.id === stage.id} onClick={() => setActiveReview(stage.id)} className={`rounded-xl px-4 py-2 text-sm font-semibold ${selected?.id === stage.id ? 'bg-indigo-600 text-white' : 'bg-indigo-50 text-indigo-700'}`}>{stage.name} · {stage.maxMarks}</button>)}</div>
      {selected ? <ReviewForm key={selected.id} projectId={id} stage={selected} busy={busy === `review-${selected.id}`} onSave={saveReview} onError={message => addToast(message, 'error')} /> : <p className="mt-4 text-amber-700">No active review rubrics are available.</p>}
      <p className="mt-5 rounded-xl bg-indigo-50 p-4 text-sm font-semibold text-indigo-900">Overall group review marks: {complete ? `${reviewTotal.toFixed(2)} / 50 (${(reviewTotal * 2).toFixed(2)}%)` : 'Incomplete — all three reviews must be submitted'}</p>
    </section>
    <section className="card p-6">
      <div className="flex flex-wrap items-start justify-between gap-4"><div><h2 className="flex items-center gap-2 text-lg font-semibold text-navy-900"><Sparkles className="h-5 w-5 text-violet-600" />Final AI evaluation</h2><p className="mt-1 text-sm text-gray-500">Requires a finalized title, all three completed group reviews, and a final submission.</p></div><button type="button" onClick={runEvaluation} disabled={!canEvaluate || busy !== '' || (evaluationForLatestSubmission && evaluation?.finalMarks != null && ['COMPLETED', 'APPROVED'].includes(evaluation?.status))} className="rounded-xl bg-indigo-600 px-4 py-2.5 text-sm font-semibold text-white disabled:cursor-not-allowed disabled:opacity-40">{busy === 'evaluation' ? 'Evaluating…' : 'Generate AI recommendation'}</button></div>
      {busy === 'evaluation' && <p role="status" className="mt-3 text-sm text-gray-600">Ollama is evaluating the report. Elapsed: {Math.floor(evaluationSeconds / 60)}m {String(evaluationSeconds % 60).padStart(2, '0')}s.</p>}
      {evaluation && !evaluationForLatestSubmission && <p className="mt-4 text-sm text-amber-700">This recommendation belongs to an earlier submission.</p>}
      {evaluation ? <EvaluationCard evaluation={evaluation} feedback={decisionFeedback} setFeedback={setDecisionFeedback} onDecision={decide} onSaveScores={saveScores} onError={message => addToast(message, 'error')} busy={busy} canDecide={canDecide} canEditScores={canEditScores} canViewScoreHistory={user?.role === 'faculty' || user?.role === 'admin'} /> : <p className="mt-4 text-sm text-gray-500">No AI recommendation has been generated.</p>}
    </section>
  </DashboardLayout>
}

function ReviewForm({ projectId, stage, busy, onSave, onError }) {
  const [awarded, setAwarded] = useState({})
  const [remarks, setRemarks] = useState({})
  const [feedback, setFeedback] = useState('')
  const [synopsisSubmitted, setSynopsisSubmitted] = useState('')
  const [fieldVisitDone, setFieldVisitDone] = useState('')
  const [researchPapersReviewed, setResearchPapersReviewed] = useState('')
  const [reviewDate, setReviewDate] = useState('')
  const [semester, setSemester] = useState('I')
  const [updateReason, setUpdateReason] = useState('')
  const [editing, setEditing] = useState(stage.status !== 'COMPLETED')
  const [history, setHistory] = useState(null)
  const [exporting, setExporting] = useState(false)
  useEffect(() => {
    setAwarded(Object.fromEntries(stage.criteria.map(item => [item.criterionId, item.awardedMarks == null ? '' : String(item.awardedMarks)])))
    setRemarks(Object.fromEntries(stage.criteria.map(item => [item.criterionId, item.remarks || ''])))
    setFeedback(stage.feedback || '')
    setSynopsisSubmitted(stage.synopsisSubmitted == null ? '' : String(stage.synopsisSubmitted))
    setFieldVisitDone(stage.fieldVisitDone == null ? '' : String(stage.fieldVisitDone))
    setResearchPapersReviewed(stage.researchPapersReviewed == null ? '' : String(stage.researchPapersReviewed))
    setReviewDate(stage.reviewDate || new Date().toISOString().slice(0, 10))
    setSemester(stage.semester || 'I')
    setUpdateReason(''); setEditing(stage.status !== 'COMPLETED'); setHistory(null)
  }, [stage.id, stage.updatedAt, stage.status])
  const entered = stage.criteria.filter(item => awarded[item.criterionId] !== '')
  const total = entered.reduce((sum, item) => sum + Number(awarded[item.criterionId]), 0)

  const save = status => {
    for (const item of stage.criteria) {
      const value = awarded[item.criterionId]
      if (value === '') { if (status === 'COMPLETED') return onError(`Enter marks for ${item.label}.`); continue }
      const mark = Number(value)
      if (!Number.isFinite(mark) || mark < 0 || mark > Number(item.maximumMarks) || Math.abs(mark * 100 - Math.round(mark * 100)) > 0.000001)
        return onError(`Enter 0–${item.maximumMarks} marks for ${item.label}.`)
    }
    if (status === 'COMPLETED' && stage.name === 'Project Review 1' && synopsisSubmitted === '') return onError('Select whether the synopsis was submitted.')
    if (status === 'COMPLETED' && stage.name === 'Project Review 2' && fieldVisitDone === '') return onError('Select whether the field visit was done.')
    if (stage.recordId && !updateReason.trim()) return onError('Enter a reason for updating this review.')
    onSave(stage, { status, criterionMarks: entered.map(item => ({ criterionId: item.criterionId, awardedMarks: Number(awarded[item.criterionId]), remarks: remarks[item.criterionId] || '' })),
      synopsisSubmitted: synopsisSubmitted === '' ? null : synopsisSubmitted === 'true',
      fieldVisitDone: fieldVisitDone === '' ? null : fieldVisitDone === 'true',
      researchPapersReviewed: researchPapersReviewed === '' ? null : Number(researchPapersReviewed),
      feedback, reviewDate, semester, updateReason })
  }

  const openHistory = async () => {
    try { setHistory(await fetchProjectReviewHistory(projectId, stage.recordId)) }
    catch (error) { onError(error.message) }
  }
  const exportSheet = async print => {
    const preview = print ? window.open('about:blank', '_blank') : null
    setExporting(true)
    try {
      const blob = await downloadProjectReviewSheet(projectId, stage.recordId)
      const url = URL.createObjectURL(blob)
      if (print) {
        if (preview) preview.location.href = url
        else window.open(url, '_blank')
      }
      else { const link = document.createElement('a'); link.href = url; link.download = `${stage.name.replaceAll(' ', '-')}.pdf`; link.click() }
      window.setTimeout(() => URL.revokeObjectURL(url), 60000)
    } catch (error) { preview?.close(); onError(error.message) }
    finally { setExporting(false) }
  }

  return <div className="mt-5 border-t pt-5">
    <div className="grid gap-3 text-sm sm:grid-cols-2 lg:grid-cols-4">{[
      ['Group number', stage.groupNumber], ['Division', stage.division], ['Project title', stage.projectTitle],
      ['Assigned guide', stage.guideName], ['Academic year', stage.academicYear], ['Semester', stage.semester || 'I'],
      ['Group members', stage.groupMembers?.length || 0], ['Status', stage.status],
    ].map(([label, value]) => <div key={label} className="rounded-xl bg-indigo-50 p-3"><p className="text-xs text-gray-500">{label}</p><p className="mt-1 font-semibold text-navy-900">{value || '—'}</p></div>)}</div>
    <div className="mt-4 overflow-x-auto"><h3 className="mb-2 font-semibold text-navy-900">Group members</h3><table className="w-full min-w-[480px] text-left text-sm"><thead><tr className="bg-gray-50"><th className="p-2">Sr. No.</th><th className="p-2">Roll number</th><th className="p-2">Student name</th></tr></thead><tbody>{(stage.groupMembers || []).map((member, index) => <tr key={member.rollNumber} className="border-b"><td className="p-2">{index + 1}</td><td className="p-2">{member.rollNumber}</td><td className="p-2">{member.studentName}</td></tr>)}</tbody></table>{!stage.groupMembers?.length && <p className="mt-2 text-sm text-amber-700">No official group allocation roster found. Check the project division and group number.</p>}</div>
    <div className="mt-5 overflow-x-auto"><h3 className="mb-2 font-semibold text-navy-900">{stage.name} rubric</h3><table className="w-full min-w-[700px] text-left text-sm"><thead><tr className="bg-indigo-50"><th className="p-2">Sr. No.</th><th className="p-2">Evaluation criterion</th><th className="p-2">Maximum</th><th className="p-2">Awarded</th><th className="p-2">Faculty remarks</th></tr></thead><tbody>{stage.criteria.map((item, index) => <tr key={item.criterionId} className="border-b"><td className="p-2">{index + 1}</td><td className="p-2">{item.label}</td><td className="p-2">{item.maximumMarks}</td><td className="p-2"><input aria-label={`Marks for ${item.label}`} type="number" min="0" max={item.maximumMarks} step="0.01" disabled={!editing || busy} value={awarded[item.criterionId] ?? ''} onChange={event => setAwarded(current => ({ ...current, [item.criterionId]: event.target.value }))} className="w-24 rounded-lg border p-2 disabled:bg-gray-50" /></td><td className="p-2"><input aria-label={`Remarks for ${item.label}`} disabled={!editing || busy} value={remarks[item.criterionId] ?? ''} onChange={event => setRemarks(current => ({ ...current, [item.criterionId]: event.target.value }))} className="w-full min-w-32 rounded-lg border p-2 disabled:bg-gray-50" /></td></tr>)}</tbody><tfoot><tr className="font-bold"><td colSpan="2" className="p-2">Total</td><td className="p-2">{stage.maxMarks}</td><td className="p-2">{entered.length === stage.criteria.length ? total.toFixed(2) : `${total.toFixed(2)} (draft)`}</td><td /></tr></tfoot></table></div>
    <div className="mt-4 grid gap-4 sm:grid-cols-2">{stage.name === 'Project Review 1' && <label className="text-sm">Synopsis submitted<select disabled={!editing} value={synopsisSubmitted} onChange={event => setSynopsisSubmitted(event.target.value)} className="mt-1 block w-full rounded-lg border p-2"><option value="">Select</option><option value="true">Yes</option><option value="false">No</option></select></label>}{stage.name === 'Project Review 2' && <><label className="text-sm">Field visit done<select disabled={!editing} value={fieldVisitDone} onChange={event => setFieldVisitDone(event.target.value)} className="mt-1 block w-full rounded-lg border p-2"><option value="">Select</option><option value="true">Yes</option><option value="false">No</option></select></label><label className="text-sm">Number of research papers reviewed<input disabled={!editing} type="number" min="0" step="1" value={researchPapersReviewed} onChange={event => setResearchPapersReviewed(event.target.value)} className="mt-1 block w-full rounded-lg border p-2" /></label></>}
      <label className="text-sm">Review date<input disabled={!editing} type="date" value={reviewDate} onChange={event => setReviewDate(event.target.value)} className="mt-1 block w-full rounded-lg border p-2" /></label><label className="text-sm">Semester<input disabled={!editing} value={semester} onChange={event => setSemester(event.target.value)} className="mt-1 block w-full rounded-lg border p-2" /></label></div>
    <label className="mt-4 block text-sm">Faculty feedback<textarea disabled={!editing} rows="2" value={feedback} onChange={event => setFeedback(event.target.value)} className="mt-1 block w-full rounded-lg border p-2" /></label>
    {stage.recordId && editing && <label className="mt-4 block text-sm">Reason for updating marks<input value={updateReason} onChange={event => setUpdateReason(event.target.value)} className="mt-1 block w-full rounded-lg border p-2" placeholder="Required when changing saved marks" /></label>}
    <p className="mt-3 text-xs text-gray-500">Last updated: {stage.updatedAt ? new Date(stage.updatedAt).toLocaleString() : 'Not saved'}{stage.updatedBy ? ` by ${stage.updatedBy}` : ''}</p>
    <div className="mt-4 flex flex-wrap gap-2">{editing ? <><button type="button" disabled={busy || !stage.groupMembers?.length} onClick={() => save('DRAFT')} className="rounded-lg border border-indigo-200 px-4 py-2 text-sm font-semibold text-indigo-700 disabled:opacity-40">Save Draft</button><button type="button" disabled={busy || !stage.groupMembers?.length} onClick={() => save('COMPLETED')} className="rounded-lg bg-indigo-600 px-4 py-2 text-sm font-semibold text-white disabled:opacity-40">{busy ? 'Saving…' : stage.recordId ? 'Update Marks' : 'Submit Evaluation'}</button></> : <button type="button" onClick={() => setEditing(true)} className="rounded-lg border border-indigo-200 px-4 py-2 text-sm font-semibold text-indigo-700">Edit Marks</button>}{stage.recordId && <><button type="button" onClick={openHistory} className="rounded-lg border px-4 py-2 text-sm">View Marks History</button><button type="button" disabled={exporting} onClick={() => exportSheet(false)} className="rounded-lg border px-4 py-2 text-sm">Export PDF</button><button type="button" disabled={exporting} onClick={() => exportSheet(true)} className="rounded-lg border px-4 py-2 text-sm">Print Evaluation Sheet</button></>}</div>
    {history && <div className="mt-4 rounded-xl bg-gray-50 p-4"><h4 className="font-semibold">Marks update history</h4>{history.length ? history.map(item => <p key={item.id} className="mt-2 text-xs text-gray-700">{item.criterion}: {item.oldMarks ?? '—'} → {item.newMarks ?? '—'} · Total {item.oldTotal} → {item.newTotal} · {item.reason} · {item.updatedBy} · {new Date(item.updatedAt).toLocaleString()}</p>) : <p className="mt-2 text-xs text-gray-500">No marks updates yet.</p>}</div>}
  </div>
}

function EvaluationCard({ evaluation, feedback, setFeedback, onDecision, onSaveScores, onError, busy, canDecide, canEditScores, canViewScoreHistory }) {
  const [editingScores, setEditingScores] = useState(false)
  const [aiScore, setAiScore] = useState(String(evaluation.totalMarks ?? ''))
  const [finalScore, setFinalScore] = useState(String(evaluation.finalMarks ?? ''))
  const [scoreReason, setScoreReason] = useState('')
  const [scoreHistory, setScoreHistory] = useState(null)

  useEffect(() => {
    setAiScore(String(evaluation.totalMarks ?? ''))
    setFinalScore(String(evaluation.finalMarks ?? ''))
    setScoreReason('')
    setEditingScores(false)
    setScoreHistory(null)
  }, [evaluation.evaluationId, evaluation.totalMarks, evaluation.finalMarks])

  const changeAiScore = value => {
    setAiScore(value)
    const score = Number(value)
    if (value !== '' && Number.isFinite(score) && evaluation.reviewMarks != null) {
      const maximum = Number(evaluation.maximumMarks) + Number(evaluation.reviewMaximumMarks || 50)
      setFinalScore(((score + Number(evaluation.reviewMarks)) * 100 / maximum).toFixed(2))
    }
  }
  const saveScores = async () => {
    const valid = (value, maximum) => value !== '' && Number.isFinite(Number(value))
      && Number(value) >= 0 && Number(value) <= Number(maximum)
      && Math.abs(Number(value) * 100 - Math.round(Number(value) * 100)) < 0.000001
    if (!valid(aiScore, evaluation.maximumMarks)) return onError(`AI score must be between 0 and ${evaluation.maximumMarks} with at most two decimal places.`)
    if (!valid(finalScore, 100)) return onError('Final score must be between 0 and 100 with at most two decimal places.')
    if (!scoreReason.trim()) return onError('Enter a reason for changing either score.')
    if (await onSaveScores(Number(aiScore), Number(finalScore), scoreReason.trim())) setEditingScores(false)
  }
  const viewHistory = async () => {
    try { setScoreHistory(await fetchAiEvaluationScoreHistory(evaluation.evaluationId)) }
    catch (error) { onError(error.message) }
  }

  return <div className="mt-5 border-t border-gray-100 pt-5">
    <div className="flex flex-wrap items-center gap-3"><span className="text-2xl font-bold text-navy-900">AI score: {evaluation.totalMarks} / {evaluation.maximumMarks}</span><span className="rounded-full bg-gray-100 px-3 py-1 text-xs font-semibold text-gray-700">{evaluation.status}</span><span className="text-xs text-gray-500">{evaluation.rubricName} · {evaluation.submissionType}</span></div>
    {evaluation.finalMarks != null && <p className="mt-2 text-sm font-semibold text-indigo-700">Group reviews: {evaluation.reviewMarks} / {evaluation.reviewMaximumMarks} · Final score: {evaluation.finalMarks} / 100</p>}
    {evaluation.generatedTotalMarks != null && <p className="mt-2 text-xs text-gray-500">AI generated {evaluation.generatedTotalMarks} / {evaluation.maximumMarks}; original normalized final score {evaluation.generatedFinalMarks} / 100. Criterion marks below remain the AI result.</p>}
    {evaluation.scoreAdjustmentReason && <p className="mt-2 text-xs text-amber-800">Faculty adjustment by {evaluation.scoreAdjustedBy}: {evaluation.scoreAdjustmentReason}</p>}
    {canEditScores && <div className="mt-4 rounded-xl border border-indigo-200 bg-indigo-50 p-4">
      <div className="flex flex-wrap items-center justify-between gap-2"><h3 className="font-semibold text-navy-900">Faculty score adjustment</h3>{!editingScores && <button type="button" disabled={busy !== ''} onClick={() => setEditingScores(true)} className="rounded-lg border border-indigo-300 bg-white px-3 py-2 text-xs font-semibold text-indigo-700">Edit AI and final scores</button>}</div>
      {editingScores && <><div className="mt-3 grid gap-3 sm:grid-cols-2"><label className="text-xs font-semibold text-gray-700">AI score / {evaluation.maximumMarks}<input aria-label="Editable AI score" type="number" min="0" max={evaluation.maximumMarks} step="0.01" value={aiScore} onChange={event => changeAiScore(event.target.value)} className="mt-1 block w-full rounded-lg border border-indigo-200 bg-white p-2 text-sm" /></label><label className="text-xs font-semibold text-gray-700">Final score / 100<input aria-label="Editable final score" type="number" min="0" max="100" step="0.01" value={finalScore} onChange={event => setFinalScore(event.target.value)} className="mt-1 block w-full rounded-lg border border-indigo-200 bg-white p-2 text-sm" /></label></div><p className="mt-2 text-xs text-gray-600">Changing the AI score suggests a new normalized final score. You can edit the final score separately before approval.</p><label className="mt-3 block text-xs font-semibold text-gray-700">Reason for change<input maxLength="1000" value={scoreReason} onChange={event => setScoreReason(event.target.value)} className="mt-1 block w-full rounded-lg border border-indigo-200 bg-white p-2 text-sm" /></label><div className="mt-3 flex gap-2"><button type="button" disabled={busy !== ''} onClick={saveScores} className="rounded-lg bg-indigo-600 px-4 py-2 text-xs font-semibold text-white disabled:opacity-40">{busy === 'scores' ? 'Saving…' : 'Save scores'}</button><button type="button" disabled={busy !== ''} onClick={() => { setEditingScores(false); setAiScore(String(evaluation.totalMarks)); setFinalScore(String(evaluation.finalMarks)) }} className="rounded-lg border border-indigo-300 bg-white px-4 py-2 text-xs font-semibold text-indigo-700">Cancel</button></div></>}
    </div>}
    {canViewScoreHistory && <button type="button" onClick={viewHistory} className="mt-3 text-xs font-semibold text-indigo-700 underline">View score edit history</button>}
    {scoreHistory && <div className="mt-2 rounded-xl bg-gray-50 p-3 text-xs text-gray-700">{scoreHistory.length ? scoreHistory.map(item => <p key={item.id} className="mt-1">AI {item.oldAiMarks} → {item.newAiMarks}; final {item.oldFinalMarks} → {item.newFinalMarks} · {item.reason} · {item.updatedBy} · {new Date(item.updatedAt).toLocaleString()}</p>) : 'No faculty score edits yet.'}</div>}
    {evaluation.overallFeedback && <p className="mt-3 rounded-xl bg-indigo-50 p-4 text-sm leading-6 text-indigo-950">{evaluation.overallFeedback}</p>}
    <div className="mt-4 grid gap-3 md:grid-cols-2">{(evaluation.details || []).map(item => <article key={item.criterionId} className="rounded-xl border border-gray-100 p-4"><div className="flex justify-between gap-3"><h3 className="text-sm font-semibold text-navy-900">{item.criterionName}</h3><span className="whitespace-nowrap text-sm font-bold text-indigo-700">{item.awardedMarks} / {item.maximumMarks}</span></div><p className="mt-2 text-xs leading-5 text-gray-600">{item.justification}</p>{item.improvementSuggestions && <p className="mt-2 text-xs leading-5 text-gray-500"><strong>Next step:</strong> {item.improvementSuggestions}</p>}</article>)}</div>
    {evaluation.decisionFeedback && <p className="mt-4 text-sm text-gray-600">Faculty decision note: {evaluation.decisionFeedback}</p>}
    {canDecide && <div className="mt-5"><label className="block text-xs font-semibold text-gray-600">Faculty decision feedback<textarea value={feedback} onChange={event => setFeedback(event.target.value)} rows="2" className="mt-1 block w-full rounded-lg border border-gray-200 px-3 py-2 text-sm" /></label><div className="mt-3 flex flex-wrap gap-2"><button type="button" disabled={busy !== '' || editingScores} onClick={() => onDecision(true)} className="inline-flex items-center gap-2 rounded-lg bg-emerald-600 px-4 py-2 text-sm font-semibold text-white disabled:opacity-50"><CheckCircle2 className="h-4 w-4" />Approve recommendation</button><button type="button" disabled={busy !== '' || editingScores} onClick={() => onDecision(false)} className="inline-flex items-center gap-2 rounded-lg border border-red-200 px-4 py-2 text-sm font-semibold text-red-700 disabled:opacity-50"><XCircle className="h-4 w-4" />Reject recommendation</button></div></div>}
  </div>
}
