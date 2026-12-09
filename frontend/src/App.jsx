import { BrowserRouter as Router, Routes, Route, Navigate } from 'react-router-dom'
import { AuthProvider } from './contexts/AuthContext'
import { ToastProvider } from './contexts/ToastContext'
import { NotificationProvider } from './contexts/NotificationContext'
import ProtectedRoute from './components/layout/ProtectedRoute'

import Landing from './pages/Landing'
import Login from './pages/Login'
import Register from './pages/Register'
import FacultyRegister from './pages/FacultyRegister'

import StudentDashboard from './pages/student/Dashboard'
import SubmitProject from './pages/student/SubmitProject'
import MyProjects from './pages/student/MyProjects'
import ProjectWorkflowDetails from './pages/student/ProjectWorkflowDetails'

import FacultyDashboard from './pages/faculty/Dashboard'
import ProjectWorkflow from './pages/faculty/ProjectWorkflow'

import AdminDashboard from './pages/admin/Dashboard'
import AdminRubrics from './pages/admin/Rubrics'
import AdminAllocations from './pages/admin/Allocations'
import AdminUsers from './pages/admin/Users'
import FacultyRequests from './pages/admin/FacultyRequests'
import AdminSettings from './pages/admin/Settings'
import AdminAnalytics from './pages/admin/Analytics'
import AdminAnnouncements from './pages/admin/Announcements'
import FacultyReviews from './pages/faculty/Reviews'
import StudentApprovals from './pages/faculty/StudentApprovals'
import PortalProjects from './pages/shared/PortalProjects'
import PortalEvaluations from './pages/shared/PortalEvaluations'
import PortalFeedback from './pages/shared/PortalFeedback'
import PortalProfile from './pages/shared/PortalProfile'
import NotificationCenter from './pages/shared/NotificationCenter'
import NotificationPreferences from './pages/shared/NotificationPreferences'

function App() {
  return (
    <Router>
      <AuthProvider>
        <NotificationProvider>
          <ToastProvider>
          <Routes>
            <Route path="/" element={<Landing />} />
            <Route path="/login" element={<Login />} />
            <Route path="/register" element={<Register />} />
            <Route path="/register/faculty" element={<FacultyRegister />} />

            {['student', 'faculty', 'admin'].flatMap(role => [
              <Route key={`${role}-notifications`} path={`/${role}/notifications`} element={
                <ProtectedRoute role={role}><NotificationCenter role={role} /></ProtectedRoute>
              } />,
              <Route key={`${role}-notification-preferences`} path={`/${role}/notifications/preferences`} element={
                <ProtectedRoute role={role}><NotificationPreferences role={role} /></ProtectedRoute>
              } />,
            ])}

            {/* Student Routes */}
            <Route path="/student/dashboard" element={
              <ProtectedRoute role="student"><StudentDashboard /></ProtectedRoute>
            } />
            <Route path="/student/submit" element={
              <ProtectedRoute role="student"><SubmitProject /></ProtectedRoute>
            } />
            <Route path="/student/projects" element={
              <ProtectedRoute role="student"><MyProjects /></ProtectedRoute>
            } />
            <Route path="/student/projects/:id" element={
              <ProtectedRoute role="student"><ProjectWorkflowDetails /></ProtectedRoute>
            } />
            <Route path="/student/evaluations" element={<ProtectedRoute role="student"><PortalEvaluations role="student" /></ProtectedRoute>} />
            <Route path="/student/feedback" element={<ProtectedRoute role="student"><PortalFeedback role="student" /></ProtectedRoute>} />
            <Route path="/student/profile" element={<ProtectedRoute role="student"><PortalProfile role="student" /></ProtectedRoute>} />

            {/* Faculty Routes */}
            <Route path="/faculty/dashboard" element={
              <ProtectedRoute role="faculty"><FacultyDashboard /></ProtectedRoute>
            } />
            <Route path="/faculty/projects/:id" element={
              <ProtectedRoute role="faculty"><ProjectWorkflow /></ProtectedRoute>
            } />
            <Route path="/faculty/projects" element={<ProtectedRoute role="faculty"><PortalProjects role="faculty" /></ProtectedRoute>} />
            <Route path="/faculty/reviews" element={<ProtectedRoute role="faculty"><FacultyReviews /></ProtectedRoute>} />
            <Route path="/faculty/student-approvals" element={<ProtectedRoute role="faculty"><StudentApprovals /></ProtectedRoute>} />
            <Route path="/faculty/evaluations" element={<ProtectedRoute role="faculty"><PortalEvaluations role="faculty" /></ProtectedRoute>} />
            <Route path="/faculty/feedback" element={<ProtectedRoute role="faculty"><PortalFeedback role="faculty" /></ProtectedRoute>} />
            <Route path="/faculty/profile" element={<ProtectedRoute role="faculty"><PortalProfile role="faculty" /></ProtectedRoute>} />

            {/* Admin Routes */}
            <Route path="/admin/dashboard" element={
              <ProtectedRoute role="admin"><AdminDashboard /></ProtectedRoute>
            } />
            <Route path="/admin/rubrics" element={
              <ProtectedRoute role="admin"><AdminRubrics /></ProtectedRoute>
            } />
            <Route path="/admin/allocations" element={
              <ProtectedRoute role="admin"><AdminAllocations /></ProtectedRoute>
            } />
            <Route path="/admin/projects/:id" element={
              <ProtectedRoute role="admin"><ProjectWorkflow /></ProtectedRoute>
            } />
            <Route path="/admin/projects" element={<ProtectedRoute role="admin"><PortalProjects role="admin" /></ProtectedRoute>} />
            <Route path="/admin/users" element={<ProtectedRoute role="admin"><AdminUsers /></ProtectedRoute>} />
            <Route path="/admin/faculty-requests" element={<ProtectedRoute role="admin"><FacultyRequests /></ProtectedRoute>} />
            <Route path="/admin/evaluations" element={<ProtectedRoute role="admin"><PortalEvaluations role="admin" /></ProtectedRoute>} />
            <Route path="/admin/analytics" element={<ProtectedRoute role="admin"><AdminAnalytics /></ProtectedRoute>} />
            <Route path="/admin/announcements" element={<ProtectedRoute role="admin"><AdminAnnouncements /></ProtectedRoute>} />
            <Route path="/admin/settings" element={<ProtectedRoute role="admin"><AdminSettings /></ProtectedRoute>} />
            <Route path="/admin/profile" element={<ProtectedRoute role="admin"><PortalProfile role="admin" /></ProtectedRoute>} />

            <Route path="*" element={<Navigate to="/" replace />} />
          </Routes>
          </ToastProvider>
        </NotificationProvider>
      </AuthProvider>
    </Router>
  )
}

export default App
