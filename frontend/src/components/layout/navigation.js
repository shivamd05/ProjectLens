import { BarChart3, Bell, BookOpenCheck, BrainCircuit, ClipboardCheck, FileText, FolderOpen, GraduationCap, LayoutDashboard, Megaphone, MessageSquareText, Settings, UploadCloud, UserRound, UserRoundCheck, Users } from 'lucide-react'

export const portalNavigation = {
  student: [
    { icon: LayoutDashboard, label: 'Dashboard', path: '/student/dashboard' },
    { icon: FolderOpen, label: 'My Projects', path: '/student/projects' },
    { icon: UploadCloud, label: 'Submit Project', path: '/student/submit' },
    { icon: BookOpenCheck, label: 'Evaluations', path: '/student/evaluations' },
    { icon: MessageSquareText, label: 'Feedback', path: '/student/feedback' },
    { icon: Bell, label: 'Notifications', path: '/student/notifications' },
    { icon: UserRound, label: 'Profile', path: '/student/profile' },
  ],
  faculty: [
    { icon: LayoutDashboard, label: 'Dashboard', path: '/faculty/dashboard' },
    { icon: UserRoundCheck, label: 'Student approvals', path: '/faculty/student-approvals' },
    { icon: FolderOpen, label: 'Assigned Projects', path: '/faculty/projects' },
    { icon: ClipboardCheck, label: 'Progress Reviews', path: '/faculty/reviews' },
    { icon: BrainCircuit, label: 'AI Evaluations', path: '/faculty/evaluations' },
    { icon: MessageSquareText, label: 'Feedback', path: '/faculty/feedback' },
    { icon: Bell, label: 'Notifications', path: '/faculty/notifications' },
    { icon: UserRound, label: 'Profile', path: '/faculty/profile' },
  ],
  admin: [
    { icon: LayoutDashboard, label: 'Dashboard', path: '/admin/dashboard' },
    { icon: Users, label: 'Users', path: '/admin/users' },
    { icon: UserRoundCheck, label: 'Faculty approvals', path: '/admin/faculty-requests' },
    { icon: FolderOpen, label: 'Projects', path: '/admin/projects' },
    { icon: GraduationCap, label: 'Student & Groups', path: '/admin/allocations' },
    { icon: BookOpenCheck, label: 'Evaluation Rubrics', path: '/admin/rubrics' },
    { icon: FileText, label: 'Evaluations', path: '/admin/evaluations' },
    { icon: BarChart3, label: 'Analytics', path: '/admin/analytics' },
    { icon: Megaphone, label: 'Announcements', path: '/admin/announcements' },
    { icon: Bell, label: 'Notifications', path: '/admin/notifications' },
    { icon: Settings, label: 'Settings', path: '/admin/settings' },
  ],
}
