import { useState } from 'react'
import { FileSpreadsheet, UploadCloud } from 'lucide-react'
import DashboardLayout from '../../components/layout/DashboardLayout'
import { PageHeader } from '../../components/portal/PortalUI'
import { approveExcelImport, cancelExcelImport, createExcelImport, fetchExcelImportPreview } from '../../services/api'

export default function AdminSettings() {
  const [token, setToken] = useState('')
  const [file, setFile] = useState(null)
  const [job, setJob] = useState(null)
  const [preview, setPreview] = useState(null)
  const [corrections, setCorrections] = useState({})
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState('')
  const [message, setMessage] = useState('')
  const upload = async () => {
    if (!file || !token.trim()) return setError('Choose a workbook and enter the configured administrator token.')
    setBusy(true); setError(''); setMessage('')
    try { const result = await createExcelImport(file, token.trim()); setJob(result); setPreview(await fetchExcelImportPreview(result.jobId, token.trim())); setCorrections({}) }
    catch (e) { setError(e.message) } finally { setBusy(false) }
  }
  const approve = async () => {
    setBusy(true); setError('')
    try { const result = await approveExcelImport(job.jobId, token.trim(), corrections); setJob(result.job); setPreview(null); setMessage(`${result.imported} valid projects imported.`) }
    catch (e) { setError(e.message) } finally { setBusy(false) }
  }
  const cancel = async () => {
    setBusy(true); setError('')
    try { setJob(await cancelExcelImport(job.jobId, token.trim())); setPreview(null); setMessage('Import cancelled.') }
    catch (e) { setError(e.message) } finally { setBusy(false) }
  }
  return <DashboardLayout><PageHeader eyebrow="Administration" title="Settings & imports" description="Preview project workbooks before approving any database changes." />
    <section className="card max-w-5xl p-6"><div className="mb-5 flex items-center gap-3"><span className="rounded-xl bg-[#EEF1FF] p-3 text-[#315BDB]"><FileSpreadsheet size={22} /></span><div><h2 className="font-semibold text-[#172554]">Import projects from Excel</h2><p className="text-sm text-[#64748B]">Records enter MySQL only after you approve the preview.</p></div></div><div className="grid gap-3 md:grid-cols-[1fr_1fr_auto]"><input aria-label="Administrator token" type="password" value={token} onChange={e => setToken(e.target.value)} placeholder="Administrator token" className="input-field text-sm" /><input aria-label="Excel workbook" type="file" accept=".xlsx,.xls" onChange={e => setFile(e.target.files?.[0] || null)} className="input-field text-sm" /><button type="button" disabled={busy} onClick={upload} className="btn-primary inline-flex items-center justify-center gap-2 text-sm disabled:opacity-50"><UploadCloud size={17} />{busy ? 'Working…' : 'Preview workbook'}</button></div>
      {job && <div className="mt-5 rounded-2xl border border-[#E4E8FA] bg-[#F8F9FF] p-4 text-sm"><div className="flex flex-wrap items-center justify-between gap-3"><strong className="text-[#172554]">{job.fileName} · {job.status}</strong>{preview && <div className="flex gap-2"><button type="button" disabled={busy} onClick={approve} className="rounded-lg bg-emerald-600 px-3 py-2 font-semibold text-white disabled:opacity-50">Approve valid projects</button><button type="button" disabled={busy} onClick={cancel} className="rounded-lg border border-[#E4E8FA] bg-white px-3 py-2 disabled:opacity-50">Cancel import</button></div>}</div><p className="mt-2 text-[#64748B]">{job.totalRecords} projects · {job.validRecords} valid · {job.invalidRecords} invalid · {job.duplicateRecords} duplicate warnings</p>{job.warnings?.map((warning, i) => <p key={i} className="mt-1 text-amber-700">{warning}</p>)}
        {preview?.records && <div className="mt-4 max-h-80 space-y-2 overflow-y-auto">{preview.records.map(row => <article key={row.recordId} className="rounded-xl bg-white p-4"><p className="font-semibold text-[#172554]">{row.title || 'Untitled'} · Group {row.groupNumber || '—'}</p><p className="mt-1 text-xs text-[#64748B]">{row.worksheet}, row {row.sourceRow} · {row.members?.length || 0} members · {row.valid ? 'Valid' : 'Needs correction'}</p>{(!row.valid || !row.academicYear) && <div className="mt-3 grid gap-2 sm:grid-cols-2"><input aria-label={`Correct title for ${row.recordId}`} placeholder="Correct title" value={corrections[row.recordId]?.title ?? ''} onChange={e => setCorrections(prev => ({ ...prev, [row.recordId]: { ...prev[row.recordId], title: e.target.value } }))} className="input-field !py-2 text-sm" /><input aria-label={`Correct academic year for ${row.recordId}`} placeholder="Academic year" value={corrections[row.recordId]?.academicYear ?? ''} onChange={e => setCorrections(prev => ({ ...prev, [row.recordId]: { ...prev[row.recordId], academicYear: e.target.value } }))} className="input-field !py-2 text-sm" /></div>}{[...(row.validationErrors || []), ...(row.duplicateWarnings || [])].map((warning, i) => <p key={i} className="mt-1 text-xs text-amber-700">{warning}</p>)}</article>)}</div>}</div>}
      {error && <p role="alert" className="mt-4 rounded-xl bg-red-50 p-3 text-sm text-red-700">{error}</p>}{message && <p role="status" className="mt-4 rounded-xl bg-emerald-50 p-3 text-sm text-emerald-700">{message}</p>}
    </section>
  </DashboardLayout>
}
