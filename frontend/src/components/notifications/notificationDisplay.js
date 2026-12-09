import {
  Bell, Brain, CalendarDays, CheckCircle, ClipboardCheck, Clock, Database, FileText,
  GraduationCap, Megaphone, MessageSquare, Settings, ShieldAlert, TriangleAlert,
  UploadCloud, UserCheck, Users,
} from 'lucide-react'
import { portalNavigation } from '../layout/navigation'

export const notificationCategories = {
  GROUP_ALLOCATION: ['Group allocation', Users],
  GUIDE_ALLOCATION: ['Guide allocation', UserCheck],
  PROJECT_TITLE: ['Project title', FileText],
  APPROVAL: ['Approvals', CheckCircle],
  REVIEW_SCHEDULE: ['Review schedule', CalendarDays],
  REVIEW_MARKS: ['Review marks', ClipboardCheck],
  PROJECT_SUBMISSION: ['Project submissions', UploadCloud],
  AI_EVALUATION: ['AI evaluation', Brain],
  FACULTY_FEEDBACK: ['Faculty feedback', MessageSquare],
  DEADLINE: ['Deadlines', Clock],
  FINAL_RESULT: ['Final results', GraduationCap],
  ANNOUNCEMENT: ['Announcements', Megaphone],
  DATA_IMPORT: ['Data import', Database],
  SYSTEM: ['System', Settings],
  SECURITY: ['Security', ShieldAlert],
  ERROR: ['Errors', TriangleAlert],
}

export function notificationCategory(category) {
  return notificationCategories[category] || ['Notification', Bell]
}

export const notificationPriorities = {
  LOW: 'Low', NORMAL: 'Normal', HIGH: 'High', URGENT: 'Urgent',
}

const localDate = new Intl.DateTimeFormat('en', {
  timeZone: 'Asia/Kolkata', year: 'numeric', month: 'numeric', day: 'numeric',
})
const relative = new Intl.RelativeTimeFormat(undefined, { numeric: 'always' })

function academicDay(date) {
  const parts = Object.fromEntries(localDate.formatToParts(date).map(({ type, value }) => [type, Number(value)]))
  return Date.UTC(parts.year, parts.month - 1, parts.day) / 86400000
}

export function notificationDateGroup(value, now = new Date()) {
  const date = new Date(value)
  if (Number.isNaN(date.getTime())) return 'Earlier'
  const today = academicDay(now)
  const daysAgo = today - academicDay(date)
  if (daysAgo === 0) return 'Today'
  if (daysAgo === 1) return 'Yesterday'
  const weekday = (new Date(today * 86400000).getUTCDay() + 6) % 7
  return daysAgo > 0 && daysAgo <= weekday ? 'This Week' : 'Earlier'
}

export function relativeNotificationTime(value) {
  const delta = new Date(value).getTime() - Date.now()
  if (!Number.isFinite(delta)) return ''
  const seconds = delta / 1000
  if (Math.abs(seconds) < 60) return 'Just now'
  for (const [unit, duration] of [['month', 2592000], ['day', 86400], ['hour', 3600], ['minute', 60]]) {
    if (Math.abs(seconds) >= duration) return relative.format(Math.trunc(seconds / duration), unit)
  }
  return 'Just now'
}

export function notificationAction(actionUrl, role) {
  if (typeof actionUrl !== 'string' || !portalNavigation[role] || !actionUrl.startsWith(`/${role}/`)) return null
  const pathname = actionUrl.split(/[?#]/, 1)[0]
  if (portalNavigation[role].some(item => item.path === pathname)) return actionUrl
  if (pathname === `/${role}/profile`) return actionUrl
  const match = pathname.match(/^\/(student|faculty|admin)\/projects\/([\w.-]+)$/)
  if (match && match[2] !== '.' && match[2] !== '..') return actionUrl
  return null
}
