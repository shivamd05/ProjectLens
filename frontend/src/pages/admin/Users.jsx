import { useEffect, useMemo, useState } from 'react'
import { Link } from 'react-router-dom'
import { Plus, Search, Users as UsersIcon } from 'lucide-react'
import DashboardLayout from '../../components/layout/DashboardLayout'
import { EmptyState, ErrorNotice, LoadingSkeleton, PageHeader, StatCard } from '../../components/portal/PortalUI'
import { useAuth } from '../../contexts/AuthContext'
import { createFacultyAccount, fetchAllocationAccounts } from '../../services/api'

export default function AdminUsers() {
  const { user } = useAuth()
  const [accounts, setAccounts] = useState({ students: [], faculty: [] })
  const [query, setQuery] = useState('')
  const [role, setRole] = useState('all')
  const [adminToken, setAdminToken] = useState('')
  const [form, setForm] = useState({ name: '', email: '', department: '', password: '' })
  const [loading, setLoading] = useState(true)
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState('')
  const [message, setMessage] = useState('')
  const refresh = () => fetchAllocationAccounts().then(setAccounts).catch(e => setError(e.message)).finally(() => setLoading(false))
  useEffect(() => { refresh() }, [])
  const people = useMemo(() => [...accounts.students.map(p => ({ ...p, role: 'student' })), ...accounts.faculty.map(p => ({ ...p, role: 'faculty' })), { id: user.id, name: user.name, email: user.email, role: 'admin' }]
    .filter(p => (role === 'all' || p.role === role) && `${p.name} ${p.email}`.toLowerCase().includes(query.toLowerCase())), [accounts, role, query, user])
  const submit = async event => {
    event.preventDefault(); setBusy(true); setError(''); setMessage('')
    try { const created = await createFacultyAccount(form, adminToken.trim()); setMessage(`Faculty account created for ${created.email}. Share the temporary password securely.`); setForm({ name: '', email: '', department: '', password: '' }); await refresh() }
    catch (e) { setError(e.message) } finally { setBusy(false) }
  }
  return <DashboardLayout><PageHeader eyebrow="Administration" title="User management" description="View current student and faculty accounts and provision faculty access." action={<Link to="/admin/faculty-requests" className="btn-primary text-sm">Review faculty requests</Link>} /><ErrorNotice message={error} />{message && <p role="status" className="mb-5 rounded-xl border border-emerald-200 bg-emerald-50 p-3 text-sm text-emerald-700">{message}</p>}
    <div className="mb-7 grid gap-4 sm:grid-cols-3"><StatCard label="Students" value={accounts.students.length} icon={UsersIcon} /><StatCard label="Faculty" value={accounts.faculty.length} icon={UsersIcon} tone="violet" /><StatCard label="Administrators visible" value={1} icon={UsersIcon} tone="green" detail="Current signed-in account" /></div>
    <div className="grid gap-6 xl:grid-cols-[1.45fr_1fr]"><section className="card overflow-hidden"><div className="flex flex-wrap gap-3 border-b border-[#E4E8FA] p-5"><div className="relative flex-1"><Search size={17} className="absolute left-3 top-1/2 -translate-y-1/2 text-[#94A3B8]" /><input aria-label="Search users" value={query} onChange={e => setQuery(e.target.value)} placeholder="Search name or email" className="input-field !py-2 !pl-10 text-sm" /></div><select aria-label="Filter role" value={role} onChange={e => setRole(e.target.value)} className="input-field !w-auto !py-2 text-sm"><option value="all">All roles</option><option value="student">Students</option><option value="faculty">Faculty</option><option value="admin">Admin</option></select></div>{loading ? <LoadingSkeleton /> : people.length ? <div className="overflow-x-auto"><table className="portal-table"><thead><tr><th>Name</th><th>Email</th><th>Role</th></tr></thead><tbody>{people.map(p => <tr key={p.id}><td className="font-semibold">{p.name}</td><td>{p.email}</td><td className="capitalize">{p.role}</td></tr>)}</tbody></table></div> : <EmptyState title="No users match this search" />}</section>
    <section className="card p-6"><div className="mb-4 flex items-center gap-2"><Plus size={18} className="text-[#315BDB]" /><h2 className="font-semibold text-[#172554]">Create faculty account</h2></div><p className="mb-5 text-sm text-[#64748B]">The configured administrator token is required by the existing provisioning API.</p><form onSubmit={submit} className="space-y-3"><label className="block text-xs font-semibold text-[#64748B]">Administrator token<input required type="password" value={adminToken} onChange={e => setAdminToken(e.target.value)} className="input-field mt-1 text-sm" /></label>{[['name','Full name','text'],['email','Email','email'],['department','Department','text'],['password','Temporary password','password']].map(([key, label, type]) => <label key={key} className="block text-xs font-semibold text-[#64748B]">{label}<input required={key !== 'department'} minLength={key === 'password' ? 10 : undefined} type={type} value={form[key]} onChange={e => setForm({ ...form, [key]: e.target.value })} className="input-field mt-1 text-sm" /></label>)}<button disabled={busy} className="btn-primary w-full text-sm disabled:opacity-50">{busy ? 'Creating…' : 'Create faculty account'}</button></form><p className="mt-5 text-xs leading-5 text-[#64748B]">Editing accounts, changing roles and activating or deactivating users require backend endpoints that are not available yet. Those controls are not shown as working actions.</p></section></div>
  </DashboardLayout>
}
