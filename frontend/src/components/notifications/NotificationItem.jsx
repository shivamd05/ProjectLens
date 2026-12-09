import { ArrowUpRight } from 'lucide-react'
import { notificationCategory, notificationPriorities, relativeNotificationTime } from './notificationDisplay'

export default function NotificationItem({ item, onOpen, action, busy, children }) {
  const [category, Icon] = notificationCategory(item.category)
  return <li className={item.read ? 'bg-white' : 'bg-[#F5F6FF]'}>
    <button
      type="button"
      onClick={onOpen}
      disabled={busy}
      className="flex w-full min-w-0 items-start gap-3 px-4 py-3.5 text-left hover:bg-indigo-50 focus-visible:relative"
    >
      <span className="mt-0.5 grid h-9 w-9 shrink-0 place-items-center rounded-xl bg-indigo-100 text-[#315BDB]">
        <Icon size={17} aria-hidden="true" />
      </span>
      <span className="min-w-0 flex-1">
        <span className="flex flex-wrap items-center gap-x-2 gap-y-1 text-xs text-[#64748B]">
          <span>{category}</span>
          {['HIGH', 'URGENT'].includes(item.priority) && <span className={`rounded-md px-1.5 py-0.5 font-semibold ${item.priority === 'URGENT' ? 'bg-red-100 text-red-700' : 'bg-amber-100 text-amber-800'}`}>
            {notificationPriorities[item.priority]}
          </span>}
        </span>
        <span className="mt-0.5 block break-words text-sm font-semibold text-[#172554]">{item.title}</span>
        <span className="mt-1 block whitespace-pre-line break-words text-sm leading-5 text-[#475569]">{item.message}</span>
        <time dateTime={item.createdAt} className="mt-1.5 block text-xs text-[#64748B]">{relativeNotificationTime(item.createdAt)}</time>
      </span>
      {!item.read && <span aria-label="Unread" className="mt-1.5 h-2 w-2 shrink-0 rounded-full bg-[#315BDB]" />}
      {action && <ArrowUpRight size={16} aria-hidden="true" className="mt-0.5 shrink-0 text-[#64748B]" />}
    </button>
    {children}
  </li>
}
