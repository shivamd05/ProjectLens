import { useState } from 'react'
import { Link } from 'react-router-dom'
import { CheckCircle2, X } from 'lucide-react'
import Logo from '../components/Logo'
import { submitFacultyAccountRequest } from '../services/api'
import { departments } from '../constants/registrationOptions'

export default function FacultyRegister() {
  const [form, setForm] = useState({ name: '', email: '', department: '', password: '', confirm: '' })
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState('')
  const [submitted, setSubmitted] = useState(false)
  const change = (key, value) => setForm(previous => ({ ...previous, [key]: value }))
  const submit = async event => {
    event.preventDefault()
    setError('')
    if (form.password !== form.confirm) return setError('Passwords do not match.')
    setBusy(true)
    try {
      await submitFacultyAccountRequest({ name: form.name, email: form.email, department: form.department, password: form.password })
      setSubmitted(true)
      setForm(previous => ({ ...previous, password: '', confirm: '' }))
    } catch (failure) { setError(failure.message) }
    finally { setBusy(false) }
  }
  return <div className="flex min-h-screen items-center justify-center bg-gradient-to-br from-[#101B49] via-[#315BDB] to-[#7547E8] p-4">
    <div className="w-full max-w-md rounded-3xl bg-white p-8 shadow-2xl sm:p-10"><Link to="/"><Logo /></Link><h1 className="mt-8 text-2xl font-extrabold text-[#172554]">Create a faculty account</h1><p className="mb-6 mt-1 text-sm text-[#64748B]">Your request will be sent to an administrator. You can sign in after approval.</p>
      <form onSubmit={submit} className="space-y-3"><label className="block text-sm font-medium">Faculty name<input required maxLength="255" autoComplete="name" value={form.name} onChange={event => change('name', event.target.value)} className="input-field mt-1" /></label><label className="block text-sm font-medium">Email<input required type="email" maxLength="320" autoComplete="email" value={form.email} onChange={event => change('email', event.target.value)} className="input-field mt-1" /></label><label className="block text-sm font-medium">Department<select required value={form.department} onChange={event => change('department', event.target.value)} className="input-field mt-1"><option value="">Select department</option>{departments.map(option => <option key={option} value={option}>{option}</option>)}</select></label><label className="block text-sm font-medium">Password<input required type="password" minLength="10" maxLength="128" autoComplete="new-password" value={form.password} onChange={event => change('password', event.target.value)} className="input-field mt-1" /><span className="text-xs text-[#64748B]">At least 10 characters</span></label><label className="block text-sm font-medium">Confirm password<input required type="password" minLength="10" maxLength="128" autoComplete="new-password" value={form.confirm} onChange={event => change('confirm', event.target.value)} className="input-field mt-1" /></label>{error && <p role="alert" className="rounded-xl bg-red-50 p-3 text-sm text-red-700">{error}</p>}<button disabled={busy} className="btn-primary w-full text-sm disabled:opacity-60">{busy ? 'Sending request…' : 'Request faculty account'}</button></form>
      <p className="mt-5 text-center text-sm text-[#64748B]">Student? <Link to="/register" className="font-semibold text-[#315BDB]">Create student account</Link></p><p className="mt-2 text-center text-sm text-[#64748B]">Already approved? <Link to="/login" className="font-semibold text-[#315BDB]">Sign in</Link></p>
    </div>
    {submitted && <div className="fixed inset-0 z-50 flex items-center justify-center bg-[#0B1335]/70 p-4" role="presentation"><div role="dialog" aria-modal="true" aria-labelledby="faculty-request-title" className="w-full max-w-sm rounded-3xl bg-white p-7 text-center shadow-2xl"><button aria-label="Close confirmation" type="button" onClick={() => setSubmitted(false)} className="ml-auto block rounded-lg p-1 text-[#64748B] hover:bg-[#F5F6FF]"><X size={19} /></button><CheckCircle2 size={48} className="mx-auto mt-2 text-[#10B981]" /><h2 id="faculty-request-title" className="mt-4 text-xl font-bold text-[#172554]">Request sent for approval</h2><p className="mt-2 text-sm leading-6 text-[#64748B]">An administrator will review your faculty account request. Sign in with this email and password after it is approved.</p><Link to="/login" className="btn-primary mt-6 inline-block w-full text-sm">Go to sign in</Link><button type="button" onClick={() => setSubmitted(false)} className="mt-3 text-sm font-semibold text-[#315BDB]">Close</button></div></div>}
  </div>
}
