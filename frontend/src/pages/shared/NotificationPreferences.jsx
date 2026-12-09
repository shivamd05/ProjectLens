import { useEffect, useState } from 'react'
import { Link } from 'react-router-dom'
import { ArrowLeft } from 'lucide-react'
import DashboardLayout from '../../components/layout/DashboardLayout'
import { ErrorNotice, LoadingSkeleton, PageHeader } from '../../components/portal/PortalUI'
import { notificationCategory } from '../../components/notifications/notificationDisplay'
import { fetchNotificationPreferences, updateNotificationPreference } from '../../services/api'

export default function NotificationPreferences({ role }) {
  const [preferences, setPreferences] = useState(null)
  const [pending, setPending] = useState('')
  const [error, setError] = useState('')
  const [request, setRequest] = useState(0)

  useEffect(() => {
    const controller = new AbortController()
    fetchNotificationPreferences(controller.signal).then(result => {
      if (!controller.signal.aborted) { setPreferences(result); setError('') }
    }).catch(failure => {
      if (!controller.signal.aborted) setError(failure.message)
    })
    return () => controller.abort()
  }, [request])

  const save = async (row, field, checked) => {
    const updated = { ...row, [field]: checked }
    setPending(row.category)
    setError('')
    try {
      const saved = await updateNotificationPreference({
        category: updated.category, inAppEnabled: updated.inAppEnabled,
        reminderEnabled: updated.reminderEnabled, emailEnabled: updated.emailEnabled,
      })
      setPreferences(previous => previous.map(item => item.category === saved.category ? saved : item))
    } catch (failure) {
      setError(failure.message)
    } finally {
      setPending('')
    }
  }

  return <DashboardLayout>
    <Link to={`/${role}/notifications`} className="mb-4 inline-flex items-center gap-2 text-sm font-semibold text-[#315BDB]"><ArrowLeft size={16} /> Notifications</Link>
    <PageHeader title="Notification preferences" description="Choose which optional updates and reminders you receive. Essential notifications stay enabled." />
    <ErrorNotice message={error} onRetry={!preferences ? () => setRequest(value => value + 1) : undefined} />
    {!preferences && !error && <LoadingSkeleton />}
    {preferences && <section className="card divide-y divide-[#E4E8FA]" aria-label="Notification categories">
      {preferences.map(row => {
        const [label, Icon] = notificationCategory(row.category)
        return <div key={row.category} className="flex flex-wrap items-center gap-3 px-4 py-3 sm:px-5">
          <Icon size={17} className="text-[#315BDB]" aria-hidden="true" />
          <span className="min-w-36 flex-1 text-sm font-semibold text-[#172554]">
            {label}{row.essential && <span className="ml-2 text-xs font-normal text-[#64748B]">Essential</span>}
          </span>
          <label className="flex items-center gap-2 text-sm text-[#475569]">
            <input type="checkbox" checked={row.inAppEnabled} disabled={row.essential || !!pending}
              onChange={event => save(row, 'inAppEnabled', event.target.checked)} aria-label={`${label} in-app notifications`} /> In app
          </label>
          <label className="flex items-center gap-2 text-sm text-[#475569]">
            <input type="checkbox" checked={row.reminderEnabled} disabled={row.essential || !!pending}
              onChange={event => save(row, 'reminderEnabled', event.target.checked)} aria-label={`${label} reminders`} /> Reminders
          </label>
        </div>
      })}
    </section>}
    {preferences && <p className="mt-4 text-sm text-[#64748B]">Email delivery is unavailable. Notifications are delivered in ProjectLens.</p>}
  </DashboardLayout>
}
