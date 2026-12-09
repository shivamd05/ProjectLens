import { useEffect, useState } from 'react'
import { useAuth } from '../../contexts/AuthContext'
import { useNotifications } from '../../contexts/NotificationContext'
import { fetchStudentApprovalStatus } from '../../services/api'
import Logo from '../Logo'

export default function StudentApprovalGate({ children }) {
  const { user, logout } = useAuth()
  const { setApprovedStudentId } = useNotifications()
  const userId = user?.id
  const [approval, setApproval] = useState(null)
  const [error, setError] = useState('')

  useEffect(() => {
    let active = true
    const check = async () => {
      try {
        const result = await fetchStudentApprovalStatus()
        if (active) {
          setApproval(result)
          setError('')
          setApprovedStudentId(result.status === 'APPROVED' ? userId : null)
        }
      } catch (e) {
        if (active) {
          setApproval(null)
          setError(e.message)
          setApprovedStudentId(null)
        }
      }
    }
    check()
    const timer = window.setInterval(check, 15000)
    return () => { active = false; window.clearInterval(timer) }
  }, [userId, setApprovedStudentId])

  if (approval?.status === 'APPROVED') return children
  const status = approval?.status
  const title = error ? 'Approval status is unavailable' : status === 'REJECTED' ? 'Group membership rejected' : status === 'UNASSIGNED' ? 'No group approval request found' : status === 'PENDING' ? 'Waiting for faculty guide approval' : 'Checking your approval status'
  const message = error ? 'The backend could not provide your approval status. Make sure it has been restarted with the latest code.'
    : status === 'REJECTED' ? 'Your assigned faculty guide rejected this request. Contact your guide or administrator to resolve it.'
      : status === 'UNASSIGNED' ? 'Ask an administrator to link your student account to your official group allocation and faculty guide.'
        : status === 'PENDING' ? 'Your faculty guide must approve your group membership before you can use the student portal. This page checks automatically.'
          : 'Please wait a moment.'
  return <main className="flex min-h-screen items-center justify-center bg-gradient-to-br from-[#101B49] via-[#315BDB] to-[#7547E8] p-4">
    <section className="w-full max-w-lg rounded-3xl bg-white p-8 text-center shadow-2xl sm:p-10">
      <div className="flex justify-center"><Logo /></div>
      <h1 className="mt-8 text-2xl font-bold text-[#172554]">{title}</h1>
      {approval?.groupNumber && <p className="mt-3 text-sm font-semibold text-[#315BDB]">Group {approval.groupNumber} · Division {approval.division} · {approval.academicYear}</p>}
      {approval?.facultyGuideName && <p className="mt-1 text-sm text-[#64748B]">Faculty guide: {approval.facultyGuideName}</p>}
      <p className="mt-4 text-sm leading-6 text-[#64748B]">{message}</p>
      {error && <p className="mt-3 text-xs text-red-600">{error}</p>}
      <button type="button" onClick={logout} className="mt-8 rounded-xl border border-[#DDE3FA] px-5 py-2.5 text-sm font-semibold text-[#172554]">Log out</button>
    </section>
  </main>
}
