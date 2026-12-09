import { useEffect, useState } from 'react'
import { Link, useNavigate } from 'react-router-dom'
import { Bell, ChevronLeft, ChevronRight, Search, Settings } from 'lucide-react'
import DashboardLayout from '../../components/layout/DashboardLayout'
import { EmptyState, ErrorNotice, LoadingSkeleton, PageHeader } from '../../components/portal/PortalUI'
import NotificationItem from '../../components/notifications/NotificationItem'
import { notificationAction, notificationCategories, notificationDateGroup, notificationPriorities } from '../../components/notifications/notificationDisplay'
import { useNotificationList } from '../../components/notifications/useNotificationList'
import { useNotifications } from '../../contexts/NotificationContext'
import { changeNotification, markAllNotificationsRead } from '../../services/api'

const defaultFilters = {
  page: 0, size: 20, status: 'ALL', query: '', category: '', priority: '', from: '', to: '',
}
const statusTabs = [['ALL', 'All'], ['UNREAD', 'Unread'], ['ARCHIVED', 'Archived']]
const fieldStyle = 'mt-1 block w-full rounded-lg border border-[#E4E8FA] bg-white px-3 py-2 text-sm font-normal text-[#172554]'

export default function NotificationCenter({ role }) {
  const [filters, setFilters] = useState(defaultFilters)
  const [query, setQuery] = useState('')
  const [busy, setBusy] = useState(false)
  const [actionError, setActionError] = useState('')
  const { count, refresh } = useNotifications()
  const navigate = useNavigate()
  const invalidDates = filters.from && filters.to && filters.from > filters.to
  const { page, error } = useNotificationList(filters, !invalidDates)

  useEffect(() => {
    const timer = window.setTimeout(() => {
      setFilters(previous => previous.query === query.trim() ? previous : { ...previous, query: query.trim(), page: 0 })
    }, 300)
    return () => window.clearTimeout(timer)
  }, [query])

  useEffect(() => {
    if (page && filters.page >= page.totalPages && filters.page > 0) {
      setFilters(previous => ({ ...previous, page: Math.max(0, page.totalPages - 1) }))
    }
  }, [page, filters.page])

  const updateFilter = (key, value) => setFilters(previous => ({ ...previous, [key]: value, page: 0 }))
  const setPage = value => setFilters(previous => ({ ...previous, page: value }))
  const groups = new Map()
  for (const item of page?.content || []) {
    const group = notificationDateGroup(item.createdAt)
    if (!groups.has(group)) groups.set(group, [])
    groups.get(group).push(item)
  }

  const run = async action => {
    setActionError('')
    setBusy(true)
    try { await action(); refresh() }
    catch (failure) { setActionError(failure.message) }
    finally { setBusy(false) }
  }

  const openItem = (item, destination) => run(async () => {
    if (!item.read) await changeNotification(item.id, 'read')
    if (destination) navigate(destination)
    else if (item.actionUrl) setActionError('The linked page is unavailable.')
  })

  const filtered = filters.status !== 'ALL' || filters.query || filters.category || filters.priority || filters.from || filters.to
  const totals = page ? `${page.totalElements} ${filtered ? 'matching' : 'total'} · ${count} unread` : `${count} unread`

  return <DashboardLayout>
    <PageHeader title="Notifications" description={totals} action={
      <Link to={`/${role}/notifications/preferences`} className="inline-flex items-center gap-2 rounded-xl border border-[#E4E8FA] bg-white px-4 py-2.5 text-sm font-semibold text-[#315BDB]">
        <Settings size={16} aria-hidden="true" /> Preferences
      </Link>
    } />
    <section className="card mb-5 p-4 sm:p-5" aria-label="Notification filters">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div className="flex flex-wrap gap-1 rounded-xl bg-[#F5F6FF] p-1">
          {statusTabs.map(([value, label]) => <button key={value} type="button" aria-pressed={filters.status === value} onClick={() => updateFilter('status', value)}
            className={`rounded-lg px-3 py-2 text-sm font-semibold ${filters.status === value ? 'bg-white text-[#315BDB] shadow-sm' : 'text-[#64748B]'}`}>
            {label}
          </button>)}
        </div>
        <button type="button" disabled={!count || busy} onClick={() => run(markAllNotificationsRead)} className="text-sm font-semibold text-[#315BDB] disabled:text-slate-400">
          Mark all as read
        </button>
      </div>
      <div className="mt-4 grid grid-cols-2 gap-3 lg:grid-cols-[minmax(11rem,2fr)_1fr_1fr_1fr_1fr]">
        <label className="col-span-2 text-xs font-semibold text-[#475569] lg:col-span-1">Search
          <span className="relative block"><Search size={16} aria-hidden="true" className="pointer-events-none absolute left-2.5 top-1/2 -translate-y-1/2 text-[#64748B]" />
            <input type="search" className={`${fieldStyle} pl-8`} value={query} onChange={event => setQuery(event.target.value)} maxLength={120} placeholder="Title or message" />
          </span>
        </label>
        <label className="text-xs font-semibold text-[#475569]">Category
          <select className={fieldStyle} value={filters.category} onChange={event => updateFilter('category', event.target.value)}>
            <option value="">All categories</option>
            {Object.entries(notificationCategories).map(([key, [label]]) => <option key={key} value={key}>{label}</option>)}
          </select>
        </label>
        <label className="text-xs font-semibold text-[#475569]">Priority
          <select className={fieldStyle} value={filters.priority} onChange={event => updateFilter('priority', event.target.value)}>
            <option value="">All priorities</option>
            {Object.entries(notificationPriorities).map(([key, label]) => <option key={key} value={key}>{label}</option>)}
          </select>
        </label>
        <label className="text-xs font-semibold text-[#475569]">From (IST)
          <input type="date" className={fieldStyle} value={filters.from} onChange={event => updateFilter('from', event.target.value)} />
        </label>
        <label className="text-xs font-semibold text-[#475569]">To (IST)
          <input type="date" className={fieldStyle} value={filters.to} onChange={event => updateFilter('to', event.target.value)} />
        </label>
      </div>
    </section>
    <ErrorNotice message={invalidDates ? 'Choose an end date on or after the start date.' : actionError || error} onRetry={error && !invalidDates ? refresh : undefined} />
    {!invalidDates && !page && !error && <LoadingSkeleton />}
    {!invalidDates && page && !groups.size && <section className="card">
      <EmptyState icon={Bell} title="You’re all caught up" description={filtered ? 'No notifications match these filters.' : 'New notifications will appear here.'} />
    </section>}
    {!invalidDates && [...groups.entries()].map(([group, items]) => <section key={group} className="card mb-4 overflow-hidden">
      <h2 className="border-b border-[#E4E8FA] px-4 py-3 text-sm font-bold text-[#172554]">{group}</h2>
      <ul className="divide-y divide-indigo-50">
        {items.map(item => {
          const destination = notificationAction(item.actionUrl, role)
          return <NotificationItem key={item.id} item={item} action={destination} busy={busy} onOpen={() => openItem(item, destination)}>
            <div className="flex flex-wrap gap-4 px-4 pb-3 text-xs font-semibold">
              <button type="button" disabled={busy} onClick={() => run(() => changeNotification(item.id, item.read ? 'unread' : 'read'))} className="text-[#315BDB] disabled:opacity-50">
                {item.read ? 'Mark as unread' : 'Mark as read'}<span className="sr-only"> {item.title}</span>
              </button>
              <button type="button" disabled={busy} onClick={() => run(() => changeNotification(item.id, item.archived ? 'restore' : 'archive'))} className="text-[#475569] disabled:opacity-50">
                {item.archived ? 'Restore' : 'Archive'}<span className="sr-only"> {item.title}</span>
              </button>
            </div>
          </NotificationItem>
        })}
      </ul>
    </section>)}
    {!invalidDates && page?.totalPages > 1 && <nav aria-label="Notification pages" className="flex items-center justify-between gap-3 rounded-xl border border-[#E4E8FA] bg-white px-4 py-3 text-sm">
      <button type="button" disabled={filters.page === 0} onClick={() => setPage(filters.page - 1)} className="inline-flex items-center gap-1 font-semibold text-[#315BDB] disabled:text-slate-400"><ChevronLeft size={17} /> Previous</button>
      <span className="text-[#64748B]">Page {page.number + 1} of {page.totalPages}</span>
      <button type="button" disabled={filters.page >= page.totalPages - 1} onClick={() => setPage(filters.page + 1)} className="inline-flex items-center gap-1 font-semibold text-[#315BDB] disabled:text-slate-400">Next <ChevronRight size={17} /></button>
    </nav>}
  </DashboardLayout>
}
