const API_BASE_URL = import.meta.env.VITE_API_BASE_URL || 'http://127.0.0.1:8000'
const TOKEN_KEY = 'projectlense_token'

function authenticatedFetch(path, options = {}) {
  const headers = new Headers(options.headers || {})
  const token = localStorage.getItem(TOKEN_KEY)
  if (token) headers.set('Authorization', `Bearer ${token}`)
  return fetch(`${API_BASE_URL}${path}`, { ...options, headers })
}

export async function request(path, options = {}) {
  const response = await authenticatedFetch(path, options)
  if (response.status === 204) return null
  const body = await response.json().catch(() => ({}))
  if (!response.ok) {
    const detail = Array.isArray(body.detail) ? body.detail.join(', ') : body.detail
    throw new Error(detail || body.message || `Request failed (${response.status})`)
  }
  return body
}
export const json = (value) => ({ headers: { 'Content-Type': 'application/json' }, body: JSON.stringify(value) })

export const apiLogin = (email, password) => request('/api/auth/login', { method: 'POST', ...json({ email, password }) })
export const apiAdminLogin = (token) => request('/api/auth/admin-login', { method: 'POST', ...json({ token }) })
export const apiRegister = (name, email, password, department, rollNumber, academicYear) => request('/api/auth/register', { method: 'POST', ...json({ name, email, password, department, rollNumber, academicYear }) })
export const submitFacultyAccountRequest = (details) => request('/api/auth/faculty-requests', { method: 'POST', ...json(details) })
export const fetchFacultyAccountRequests = () => request('/api/admin/faculty-requests')
export const decideFacultyAccountRequest = (id, decision) => request(`/api/admin/faculty-requests/${encodeURIComponent(id)}/${decision}`, { method: 'POST' })
export const fetchCurrentUser = () => request('/api/auth/me')
export const revokeSession = () => request('/api/auth/logout', { method: 'POST' })

function normalizeProject(project) {
  if (!project) return project
  const ai = project.ai_evaluation || project.aiEvaluation
  const faculty = project.faculty_evaluation || project.facultyEvaluation
  const statusMap = { pending_reviews: 'submitted', under_review: 'under-review', evaluated: 'evaluated', approved: 'approved' }
  return { ...project, submittedAt: project.submitted_at || project.submittedAt,
    studentName: project.student_name || project.studentName,
    academicYear: project.academic_year || project.academicYear,
    facultyGuide: project.faculty_guide || project.facultyGuide,
    aiEvaluation: ai ? { ...ai, overallScore: ai.overall_score ?? ai.overallScore,
      maximumMarks: ai.maximum_marks ?? ai.maximumMarks ?? 100,
      criterionScores: ai.criterion_scores || ai.criterionScores } : undefined,
    facultyEvaluation: faculty ? { ...faculty, finalScore: faculty.final_score ?? faculty.finalScore } : undefined,
    status: statusMap[project.status] || project.status }
}
export async function uploadProjectReport(formData) { return request('/api/projects/upload', { method: 'POST', body: formData }) }
export async function fetchProjects() { return (await request('/api/projects')).map(normalizeProject) }
export async function fetchProjectsWithSubmissionTypes() {
  const projects = await fetchProjects()
  return Promise.all(projects.map(async project => {
    if (project.file_type || project.submission_type) return project
    try {
      const submissions = await fetchProjectSubmissions(project.id)
      return { ...project, submission_type: submissions[0]?.submissionType || null }
    } catch { return project }
  }))
}
export function formatAiScore(project) {
  const score = project.aiEvaluation?.overallScore
  return score == null ? '—' : `${score}/${project.aiEvaluation.maximumMarks}`
}
export function averageAiScore(projects) {
  const scores = projects.map(project => project.aiEvaluation?.overallScore)
    .filter(score => score != null).map(Number)
  return scores.length ? Math.round(scores.reduce((sum, score) => sum + score, 0) / scores.length) : null
}
export async function fetchProjectById(id) { return normalizeProject(await request(`/api/projects/${encodeURIComponent(id)}`)) }
export async function submitFacultyReview(id, reviewData) { return request(`/api/projects/${encodeURIComponent(id)}/faculty-review`, { method: 'POST', ...json(reviewData) }) }
export async function approveProjectEvaluation(id, approvalData) { return request(`/api/projects/${encodeURIComponent(id)}/approve`, { method: 'POST', ...json(approvalData) }) }

export const fetchFacultyGuides = () => request('/api/faculty-guides')
export const createProject = (project) => request('/api/projects', { method: 'POST', ...json(project) })
export const uploadProjectSubmission = (projectId, file) => {
  const data = new FormData(); data.append('file', file)
  return request(`/api/projects/${encodeURIComponent(projectId)}/submissions`, { method: 'POST', body: data })
}
export const fetchProjectSubmissions = (projectId) => request(`/api/projects/${encodeURIComponent(projectId)}/submissions`)
export const fetchProjectReviews = (projectId) => request(`/api/projects/${encodeURIComponent(projectId)}/reviews`)
export const fetchProjectReviewSummary = (projectId) => request(`/api/projects/${encodeURIComponent(projectId)}/reviews/summary`)
export const fetchProjectReviewHistory = (projectId, recordId) => request(`/api/projects/${encodeURIComponent(projectId)}/reviews/${recordId}/history`)
export async function downloadProjectReviewSheet(projectId, recordId) {
  const token = localStorage.getItem(TOKEN_KEY)
  const response = await fetch(`${API_BASE_URL}/api/projects/${encodeURIComponent(projectId)}/reviews/${recordId}/sheet`, {
    headers: token ? { Authorization: `Bearer ${token}` } : {},
  })
  if (!response.ok) {
    const error = await response.json().catch(() => ({}))
    throw new Error(error.detail || `Could not export review sheet (${response.status})`)
  }
  return response.blob()
}
export const saveProjectReview = (projectId, review, recordId) => request(
  `/api/projects/${encodeURIComponent(projectId)}/reviews${recordId ? `/${recordId}` : ''}`,
  { method: recordId ? 'PUT' : 'POST', ...json(review) },
)
export const requestAiEvaluation = (projectId) => request(`/api/projects/${encodeURIComponent(projectId)}/evaluate`, { method: 'POST' })
export const fetchProjectEvaluation = (projectId) => request(`/api/projects/${encodeURIComponent(projectId)}/evaluation`)
export const approveAiEvaluation = (evaluationId, feedback = '') => request(`/api/evaluations/${evaluationId}/approve`, { method: 'POST', ...json({ feedback }) })
export const rejectAiEvaluation = (evaluationId, feedback = '') => request(`/api/evaluations/${evaluationId}/reject`, { method: 'POST', ...json({ feedback }) })
export const updateAiEvaluationScores = (evaluationId, aiScore, finalScore, reason) => request(`/api/evaluations/${evaluationId}/scores`, { method: 'PUT', ...json({ aiScore, finalScore, reason }) })
export const fetchAiEvaluationScoreHistory = (evaluationId) => request(`/api/evaluations/${evaluationId}/score-history`)

export const fetchRubrics = () => request('/api/rubrics')
export const saveRubric = (rubric, id) => request(id ? `/api/rubrics/${id}` : '/api/rubrics', {
  method: id ? 'PUT' : 'POST', ...json(rubric),
})
export const fetchReviewStages = () => request('/api/review-stages')
export const updateReviewStage = (id, maxMarks) => request(`/api/admin/review-stages/${id}`, {
  method: 'PUT', ...json({ maxMarks: Number(maxMarks) }),
})

async function adminRequest(path, token, options = {}) {
  const headers = new Headers(options.headers || {})
  headers.set('X-Admin-Token', token)
  return request(path, { ...options, headers })
}
export async function createExcelImport(file, adminToken) {
  const data = new FormData(); data.append('file', file)
  return adminRequest('/api/v1/admin/excel-imports', adminToken, { method: 'POST', body: data })
}
export const fetchExcelImportPreview = (jobId, token) => adminRequest(`/api/v1/admin/excel-imports/${jobId}/preview`, token)
export const approveExcelImport = (jobId, token, corrections = {}) => adminRequest(`/api/v1/admin/excel-imports/${jobId}/approve`, token, { method: 'POST', ...json({ corrections }) })
export const cancelExcelImport = (jobId, token) => adminRequest(`/api/v1/admin/excel-imports/${jobId}/cancel`, token, { method: 'POST' })
export const createFacultyAccount = (faculty, token) => adminRequest('/api/v1/admin/users/faculty', token, { method: 'POST', ...json(faculty) })
export const checkProjectSimilarity = (project) => request('/api/v1/projects/similarity-checks', { method: 'POST', ...json(project) })

export const fetchAllocations = () => request('/api/admin/student-allocations')
export const fetchAllocationAccounts = () => request('/api/admin/student-allocations/accounts')
export const createAllocation = (data) => request('/api/admin/student-allocations', { method: 'POST', ...json(data) })
export const updateAllocation = (id, data) => request(`/api/admin/student-allocations/${id}`, { method: 'PUT', ...json(data) })
export const deleteAllocation = (id) => request(`/api/admin/student-allocations/${id}`, { method: 'DELETE' })
export const importAllocations = (records) => request('/api/admin/student-allocations/import', { method: 'POST', ...json({ records }) })
export const assignGroupGuide = (group, data) => request(`/api/admin/groups/${group}/guide`, { method: 'PUT', ...json(data) })
export const fetchMyAllocation = () => request('/api/student/my-allocation')
export const fetchStudentApprovalStatus = () => request('/api/student/approval-status')
export const fetchMyFacultyGroups = () => request('/api/faculty/my-groups')
export const fetchStudentApprovals = () => request('/api/faculty/student-approvals')
export const decideStudentApproval = (id, decision) => request(`/api/faculty/student-approvals/${encodeURIComponent(id)}/${decision}`, { method: 'POST' })

const NOTIFICATIONS = '/api/notifications'

export function fetchNotifications(filters, signal) {
  const params = new URLSearchParams()
  for (const [key, value] of Object.entries(filters)) {
    if (value !== '' && value != null) params.set(key, value)
  }
  return request(`${NOTIFICATIONS}?${params}`, { signal })
}

export const fetchUnreadNotificationCount = (signal) => request(`${NOTIFICATIONS}/unread-count`, { signal })
export const changeNotification = (id, action) => request(`${NOTIFICATIONS}/${encodeURIComponent(id)}/${action}`, { method: 'PATCH' })
export const markAllNotificationsRead = () => request(`${NOTIFICATIONS}/read-all`, { method: 'PATCH' })
export const fetchNotificationPreferences = (signal) => request(`${NOTIFICATIONS}/preferences`, { signal })
export const updateNotificationPreference = (preference) => request(`${NOTIFICATIONS}/preferences`, { method: 'PUT', ...json(preference) })

export async function watchNotifications(signal, { onConnect, onActivity, onNotification }) {
  const response = await authenticatedFetch(`${NOTIFICATIONS}/stream`, {
    signal,
    headers: { Accept: 'text/event-stream' },
  })
  if (!response.ok || !response.body || !response.headers.get('Content-Type')?.includes('text/event-stream')) {
    await response.body?.cancel()
    throw new Error('Notification stream unavailable')
  }
  const reader = response.body.getReader()
  const decoder = new TextDecoder()
  let buffer = ''
  let eventName = ''
  try {
    onConnect()
    while (!signal.aborted) {
      const { done, value } = await reader.read()
      if (done) break
      onActivity()
      buffer += decoder.decode(value, { stream: true })
      let newline = buffer.indexOf('\n')
      while (newline !== -1) {
        const line = buffer.slice(0, newline).replace(/\r$/, '')
        buffer = buffer.slice(newline + 1)
        if (line.startsWith('event:')) eventName = line.slice(6).trim()
        if (line === '') {
          if (eventName === 'notifications') onNotification()
          eventName = ''
        }
        newline = buffer.indexOf('\n')
      }
    }
  } finally {
    reader.releaseLock()
  }
}
