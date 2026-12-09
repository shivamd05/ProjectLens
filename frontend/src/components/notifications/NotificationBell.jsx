import { useEffect, useId, useRef, useState } from 'react'
import { Link, useLocation, useNavigate } from 'react-router-dom'
import { Bell } from 'lucide-react'
import { useNotifications } from '../../contexts/NotificationContext'
import { changeNotification, markAllNotificationsRead } from '../../services/api'
import NotificationItem from './NotificationItem'
import { notificationAction } from './notificationDisplay'
import { useNotificationList } from './useNotificationList'

export default function NotificationBell({ role, closeProfile }) {
  const { count, refresh } = useNotifications()
  const [open, setOpen] = useState(false)
  const [status, setStatus] = useState('ALL')
  const [busy, setBusy] = useState(false)
  const [actionError, setActionError] = useState('')
  const panelId = useId()
  const bell = useRef(null)
  const wrapper = useRef(null)
  const activeTab = useRef(null)
  const list = useRef(null)
  const navigate = useNavigate()
  const location = useLocation()
  const { page, error } = useNotificationList({ page: 0, size: 9, status }, open)
  const items = page?.content || []

  useEffect(() => { setOpen(false) }, [location.key])
  useEffect(() => {
    if (!open) return
    activeTab.current?.focus()
    const dismissOutside = event => {
      if (!wrapper.current?.contains(event.target)) setOpen(false)
    }
    const dismissOnEscape = event => {
      if (event.key === 'Escape') {
        setOpen(false)
        bell.current?.focus()
      }
    }
    document.addEventListener('pointerdown', dismissOutside)
    document.addEventListener('keydown', dismissOnEscape)
    return () => {
      document.removeEventListener('pointerdown', dismissOutside)
      document.removeEventListener('keydown', dismissOnEscape)
    }
  }, [open])

  const moveFocus = event => {
    if (!['ArrowDown', 'ArrowUp', 'Home', 'End'].includes(event.key)) return
    const buttons = [...(list.current?.querySelectorAll('button:not(:disabled)') || [])]
    if (!buttons.length) return
    const current = buttons.indexOf(document.activeElement)
    if (current < 0 && event.key === 'ArrowUp') return
    event.preventDefault()
    let next = 0
    if (event.key === 'End') next = buttons.length - 1
    if (event.key === 'ArrowDown') next = Math.min(buttons.length - 1, current + 1)
    if (event.key === 'ArrowUp') next = Math.max(0, current - 1)
    buttons[next].focus()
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
    if (destination) {
      setOpen(false)
      navigate(destination)
    } else if (item.actionUrl) {
      setActionError('The linked page is unavailable.')
    }
  })

  return <div ref={wrapper} className="sm:relative">
    <button
      ref={bell}
      type="button"
      aria-label={count > 0 ? `Notifications, ${count} unread` : 'Notifications'}
      aria-expanded={open}
      aria-controls={open ? panelId : undefined}
      onClick={() => {
        closeProfile()
        setActionError('')
        if (!open) refresh()
        setOpen(!open)
      }}
      className="relative rounded-xl border border-[#E4E8FA] bg-white p-2.5 text-[#64748B] hover:text-[#315BDB]"
    >
      <Bell size={18} aria-hidden="true" />
      {count > 0 && <span aria-hidden="true" className="absolute -right-1.5 -top-1.5 min-w-5 rounded-full bg-red-600 px-1 text-center text-[10px] font-bold leading-5 text-white">{count > 99 ? '99+' : count}</span>}
    </button>
    {open && <section
      id={panelId}
      aria-label="Recent notifications"
      onKeyDown={moveFocus}
      className="absolute inset-x-3 top-full z-50 mt-2 overflow-hidden rounded-2xl border border-[#E4E8FA] bg-white shadow-xl shadow-indigo-950/15 sm:inset-x-auto sm:right-0 sm:w-[400px]"
    >
      <div className="border-b border-[#E4E8FA] px-4 pt-4">
        <div className="flex flex-wrap items-start justify-between gap-2">
          <div>
            <h2 className="font-bold text-[#172554]">Notifications</h2>
            <p className="mt-0.5 text-xs text-[#64748B]" aria-live="polite">{count} unread</p>
          </div>
          <button type="button" disabled={busy || !count} className="text-xs font-semibold text-[#315BDB] disabled:text-slate-400" onClick={() => run(markAllNotificationsRead)}>
            Mark all as read
          </button>
        </div>
        <div aria-label="Show notifications" className="mt-3 flex gap-4">
          {[['ALL', 'All'], ['UNREAD', 'Unread']].map(([value, label]) => (
            <button key={value} ref={status === value ? activeTab : null} type="button" aria-pressed={status === value} onClick={() => setStatus(value)}
              className={`border-b-2 px-1 pb-2 text-sm font-semibold ${status === value ? 'border-[#315BDB] text-[#315BDB]' : 'border-transparent text-[#64748B]'}`}>
              {label}
            </button>
          ))}
        </div>
      </div>
      {(error || actionError) && <div role="alert" className="bg-red-50 px-4 py-2 text-xs text-red-700">
        {actionError || error} {error && <button type="button" onClick={refresh} className="font-semibold underline">Try again</button>}
      </div>}
      {!page && !error && <p role="status" className="px-4 py-6 text-sm text-[#64748B]">Loading notifications…</p>}
      {!!page && !items.length && <p className="px-4 py-6 text-sm text-[#64748B]">You’re all caught up. New notifications will appear here.</p>}
      {!!items.length && <ul ref={list} className="max-h-[min(54vh,460px)] divide-y divide-indigo-50 overflow-y-auto">
        {items.map(item => {
          const destination = notificationAction(item.actionUrl, role)
          return <NotificationItem key={item.id} item={item} busy={busy} action={destination} onOpen={() => openItem(item, destination)} />
        })}
      </ul>}
      <Link to={`/${role}/notifications`} onClick={() => setOpen(false)} className="block border-t border-[#E4E8FA] px-4 py-3 text-center text-sm font-semibold text-[#315BDB] hover:bg-indigo-50">
        View all notifications
      </Link>
    </section>}
  </div>
}
