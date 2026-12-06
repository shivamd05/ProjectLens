import { useState } from 'react'
import { Link, useLocation, useNavigate } from 'react-router-dom'
import { Bell, ChevronDown, ChevronRight, LogOut, Menu, PanelLeftClose, Search, UserRound, X } from 'lucide-react'
import { useAuth } from '../../contexts/AuthContext'
import Logo from '../Logo'
import { portalNavigation } from './navigation'

export default function DashboardLayout({ children, sidebarItems }) {
  const [mobileOpen, setMobileOpen] = useState(false)
  const [collapsed, setCollapsed] = useState(false)
  const [menu, setMenu] = useState('')
  const [search, setSearch] = useState('')
  const { user, logout } = useAuth()
  const location = useLocation()
  const navigate = useNavigate()
  const items = portalNavigation[user?.role] || sidebarItems || []
  const active = [...items].reverse().find(item => location.pathname === item.path || location.pathname.startsWith(`${item.path}/`))
  const role = user?.role || 'student'

  const signOut = async () => {
    setMenu('')
    try { await logout() } finally { navigate('/login') }
  }
  const submitSearch = event => {
    event.preventDefault()
    navigate(`/${role}/projects?q=${encodeURIComponent(search.trim())}`)
    setMenu('')
  }
  return <div className="app-shell min-h-screen">
    {mobileOpen && <button aria-label="Close navigation" className="fixed inset-0 z-40 bg-[#0B1335]/60 lg:hidden" onClick={() => setMobileOpen(false)} />}
    <aside className={`fixed inset-y-0 left-0 z-50 flex flex-col bg-[#101B49] text-white shadow-2xl shadow-[#101B49]/20 transition-all duration-200 ${mobileOpen ? 'translate-x-0' : '-translate-x-full'} ${collapsed ? 'lg:w-[82px]' : 'lg:w-[264px]'} w-[264px] lg:translate-x-0`}>
      <div className={`flex items-center gap-2 border-b border-white/10 px-5 py-5 ${collapsed ? 'lg:justify-center' : 'justify-between'}`}>
        <Link to={`/${role}/dashboard`} onClick={() => setMobileOpen(false)} className="min-w-0 flex-1"><Logo className="h-9 w-9 !bg-white !text-[#315BDB]" textClassName={`text-lg font-extrabold tracking-tight text-white ${collapsed ? 'lg:hidden' : ''}`} /></Link>
        <button aria-label="Close menu" className="rounded-lg p-1 text-white/70 lg:hidden" onClick={() => setMobileOpen(false)}><X size={20} /></button>
      </div>
      <p className={`px-6 pt-2 text-[10px] font-semibold uppercase tracking-[.2em] text-indigo-200 ${collapsed ? 'lg:hidden' : ''}`}>Evaluate • Learn • Improve</p>
      <div className={`mx-3 mt-6 flex items-center gap-3 rounded-2xl border border-white/10 bg-white/[.07] p-3 ${collapsed ? 'lg:justify-center' : ''}`}>
        <span className="flex h-10 w-10 shrink-0 items-center justify-center rounded-xl bg-gradient-to-br from-[#315BDB] to-[#7547E8] font-bold">{user?.name?.charAt(0)?.toUpperCase() || 'U'}</span>
        <div className={`min-w-0 ${collapsed ? 'lg:hidden' : ''}`}><p className="truncate text-sm font-semibold">{user?.name || 'Account'}</p><p className="text-xs capitalize text-indigo-200">{role}</p></div>
      </div>
      <p className={`px-6 pb-2 pt-7 text-[10px] font-bold uppercase tracking-[.22em] text-indigo-300/70 ${collapsed ? 'lg:hidden' : ''}`}>Workspace</p>
      <nav aria-label={`${role} navigation`} className="flex-1 space-y-1 overflow-y-auto px-3 pb-4">
        {items.map(item => {
          const selected = active?.path === item.path
          return <Link key={item.path} to={item.path} title={collapsed ? item.label : undefined} aria-current={selected ? 'page' : undefined} onClick={() => setMobileOpen(false)} className={`sidebar-link ${selected ? 'active' : ''} ${collapsed ? 'lg:justify-center lg:px-2' : ''}`}><item.icon className="h-5 w-5 shrink-0" /><span className={collapsed ? 'lg:hidden' : ''}>{item.label}</span>{selected && !collapsed && <ChevronRight size={16} className="ml-auto" />}</Link>
        })}
      </nav>
      <div className="border-t border-white/10 p-3">
        <button type="button" onClick={() => setCollapsed(value => !value)} className="sidebar-link hidden w-full lg:flex" aria-label={collapsed ? 'Expand sidebar' : 'Collapse sidebar'}><PanelLeftClose size={19} className={collapsed ? 'rotate-180' : ''} /><span className={collapsed ? 'lg:hidden' : ''}>Collapse menu</span></button>
        <button type="button" onClick={signOut} className="sidebar-link w-full text-rose-200 hover:bg-rose-400/10 hover:text-white"><LogOut size={19} /><span className={collapsed ? 'lg:hidden' : ''}>Log out</span></button>
      </div>
    </aside>
    <div className={`min-h-screen transition-[margin] duration-200 ${collapsed ? 'lg:ml-[82px]' : 'lg:ml-[264px]'}`}>
      <header className="sticky top-0 z-30 flex h-[76px] items-center gap-4 border-b border-[#E4E8FA] bg-white/95 px-4 backdrop-blur-xl sm:px-6 lg:px-8">
        <button type="button" aria-label="Open navigation" className="rounded-xl p-2 text-[#172554] hover:bg-[#F5F6FF] lg:hidden" onClick={() => setMobileOpen(true)}><Menu size={22} /></button>
        <div className="hidden min-w-0 flex-1 items-center gap-2 text-sm text-[#64748B] sm:flex"><span className="capitalize">{role} portal</span><ChevronRight size={14} /><span className="truncate font-semibold text-[#172554]">{active?.label || 'Project details'}</span></div>
        <form onSubmit={submitSearch} role="search" className="relative min-w-0 flex-1 sm:max-w-sm"><Search size={17} className="absolute left-3 top-1/2 -translate-y-1/2 text-[#94A3B8]" /><input aria-label="Search projects" value={search} onChange={event => setSearch(event.target.value)} placeholder="Search projects…" className="h-10 w-full rounded-xl border border-[#E4E8FA] bg-[#F8F9FF] pl-10 pr-3 text-sm text-[#172554] outline-none focus:border-[#315BDB]" /></form>
        <div className="relative"><button type="button" aria-label="Notifications" aria-expanded={menu === 'notifications'} onClick={() => setMenu(menu === 'notifications' ? '' : 'notifications')} className="relative rounded-xl border border-[#E4E8FA] bg-white p-2.5 text-[#64748B] hover:text-[#315BDB]"><Bell size={18} /><span className="absolute -right-1 -top-1 rounded-full bg-[#7547E8] px-1.5 text-[10px] font-bold text-white">0</span></button>{menu === 'notifications' && <div className="absolute right-0 top-12 w-64 rounded-2xl border border-[#E4E8FA] bg-white p-4 text-sm shadow-xl"><p className="font-semibold text-[#172554]">Notifications</p><p className="mt-2 text-[#64748B]">No notifications are available yet.</p></div>}</div>
        <div className="relative"><button type="button" aria-label="Open profile menu" aria-expanded={menu === 'profile'} onClick={() => setMenu(menu === 'profile' ? '' : 'profile')} className="flex items-center gap-2 rounded-xl p-1.5 hover:bg-[#F5F6FF]"><span className="flex h-9 w-9 items-center justify-center rounded-xl bg-gradient-to-br from-[#315BDB] to-[#7547E8] text-sm font-bold text-white">{user?.name?.charAt(0)?.toUpperCase() || 'U'}</span><span className="hidden max-w-32 truncate text-left text-sm font-semibold text-[#172554] md:block">{user?.name}</span><ChevronDown size={14} className="hidden text-[#64748B] md:block" /></button>{menu === 'profile' && <div className="absolute right-0 top-12 w-48 rounded-2xl border border-[#E4E8FA] bg-white p-2 shadow-xl"><Link to={`/${role}/profile`} onClick={() => setMenu('')} className="flex items-center gap-2 rounded-xl px-3 py-2 text-sm text-[#172554] hover:bg-[#F5F6FF]"><UserRound size={16} />My profile</Link><button type="button" onClick={signOut} className="flex w-full items-center gap-2 rounded-xl px-3 py-2 text-left text-sm text-rose-600 hover:bg-rose-50"><LogOut size={16} />Log out</button></div>}</div>
      </header>
      <main className="mx-auto max-w-[1600px] p-4 sm:p-6 lg:p-8">{children}</main>
    </div>
  </div>
}
