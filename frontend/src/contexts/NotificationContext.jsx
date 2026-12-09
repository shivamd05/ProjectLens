import { createContext, useCallback, useContext, useEffect, useMemo, useState } from 'react'
import { useAuth } from './AuthContext'
import { fetchUnreadNotificationCount, watchNotifications } from '../services/api'

const NotificationContext = createContext(null)
const POLL_INTERVAL = 15000

export function NotificationProvider({ children }) {
  const { user } = useAuth()
  const [approvedStudentId, setApprovedStudentId] = useState(null)
  const userId = user?.role === 'student' && approvedStudentId !== user.id ? null : user?.id
  const [count, setCount] = useState(0)
  const [revision, setRevision] = useState(0)
  const refresh = useCallback(() => setRevision(value => value + 1), [])

  useEffect(() => {
    if (!user) setApprovedStudentId(null)
  }, [user])

  useEffect(() => {
    if (!userId) { setCount(0); return }
    const controller = new AbortController()
    fetchUnreadNotificationCount(controller.signal)
      .then(result => { if (!controller.signal.aborted) setCount(result.count) })
      .catch(() => {})
    return () => controller.abort()
  }, [userId, revision])

  useEffect(() => {
    if (!userId) return
    const controller = new AbortController()
    let lastActivity = 0
    let lastRefresh = Date.now()
    let retryDelay = 1000
    let retryTimer
    let refreshTimer
    const notify = () => {
      if (refreshTimer || controller.signal.aborted) return
      refreshTimer = window.setTimeout(() => {
        refreshTimer = undefined
        lastRefresh = Date.now()
        refresh()
      }, 100)
    }
    const connect = async () => {
      try {
        await watchNotifications(controller.signal, {
          onConnect: () => { lastActivity = Date.now(); retryDelay = 1000; notify() },
          onActivity: () => { lastActivity = Date.now() },
          onNotification: notify,
        })
      } catch {
        // The polling timer covers network failures and servers without stream access.
      } finally {
        lastActivity = 0
        if (!controller.signal.aborted) {
          retryTimer = window.setTimeout(connect, retryDelay)
          retryDelay = Math.min(retryDelay * 2, POLL_INTERVAL)
        }
      }
    }
    const poll = window.setInterval(() => {
      const now = Date.now()
      if (document.visibilityState === 'visible' && (now - lastActivity > 45000 || now - lastRefresh >= 60000)) notify()
    }, POLL_INTERVAL)
    const onVisible = () => { if (document.visibilityState === 'visible') notify() }
    document.addEventListener('visibilitychange', onVisible)
    window.addEventListener('focus', notify)
    connect()
    return () => {
      controller.abort()
      window.clearTimeout(retryTimer)
      window.clearTimeout(refreshTimer)
      window.clearInterval(poll)
      document.removeEventListener('visibilitychange', onVisible)
      window.removeEventListener('focus', notify)
    }
  }, [userId, refresh])

  const value = useMemo(() => ({ count, revision, refresh, setApprovedStudentId }), [count, revision, refresh])
  return <NotificationContext.Provider value={value}>{children}</NotificationContext.Provider>
}

export function useNotifications() {
  return useContext(NotificationContext)
}
