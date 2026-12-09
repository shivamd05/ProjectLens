import { useEffect, useState } from 'react'
import { useNotifications } from '../../contexts/NotificationContext'
import { fetchNotifications } from '../../services/api'

export function useNotificationList(filters, enabled = true) {
  const { revision } = useNotifications()
  const key = JSON.stringify(filters)
  const [result, setResult] = useState({ key: '', page: null, error: '' })

  useEffect(() => {
    if (!enabled) return
    const controller = new AbortController()
    fetchNotifications(JSON.parse(key), controller.signal).then(page => {
      if (!controller.signal.aborted) setResult({ key, page, error: '' })
    }).catch(error => {
      if (!controller.signal.aborted) {
        setResult(previous => ({ key, page: previous.key === key ? previous.page : null, error: error.message }))
      }
    })
    return () => controller.abort()
  }, [enabled, key, revision])

  return result.key === key ? result : { page: null, error: '' }
}
