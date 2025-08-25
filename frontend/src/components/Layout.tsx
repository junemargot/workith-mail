import { useEffect, useState } from 'react'
import { Link, useLocation } from 'react-router-dom'
import { useMailTranslation, useFiltersTranslation, useTemplatesTranslation, useSignaturesTranslation, useUserTranslation } from '../hooks/useTranslation'
import { useAuthStore } from '../stores/authStore'
import { useNotificationStore } from '../stores/notificationStore'
import { ConnectionStatus } from './ui/ConnectionStatus'
import { NotificationCenter } from './ui/NotificationCenter'
import LanguageSelector from './LanguageSelector'

interface LayoutProps {
  children: React.ReactNode
}

export default function Layout({ children }: LayoutProps) {
  const user = useAuthStore((state) => state.user)
  const token = useAuthStore((state) => state.token)
  const isAuthenticated = useAuthStore((state) => state.isAuthenticated)
  const logout = useAuthStore((state) => state.logout)
  const { connect, disconnect } = useNotificationStore()
  const [sidebarOpen, setSidebarOpen] = useState(false)
  const location = useLocation()

  // 디버깅을 위한 로그
  console.log('[Layout] Render with:', {
    hasUser: !!user,
    userName: user?.name,
    userEmail: user?.email,
    hasToken: !!token,
    isAuthenticated,
  })

  // WebSocket 연결 관리
  useEffect(() => {
    if (token) {
      connect()
    }

    return () => {
      disconnect()
    }
  }, [token, connect, disconnect])

  const { t: tMail } = useMailTranslation()
  const { t: tFilters } = useFiltersTranslation()
  const { t: tTemplates } = useTemplatesTranslation()
  const { t: tSignatures } = useSignaturesTranslation()
  const { t: tUser } = useUserTranslation()
  
  const navigation = [
    { name: tMail('inbox'), href: '/mailbox/inbox', icon: '📥' },
    { name: tMail('sent'), href: '/mailbox/sent', icon: '📤' },
    { name: tMail('drafts'), href: '/mailbox/drafts', icon: '📝' },
    { name: tMail('trash'), href: '/mailbox/trash', icon: '🗑️' },
    { name: tFilters('filters'), href: '/filters', icon: '⚙️' },
    { name: tTemplates('templates'), href: '/templates', icon: '📄' },
    { name: tSignatures('signatures'), href: '/signatures', icon: '✍️' },
  ]

  const handleLogout = async () => {
    await logout()
  }

  return (
    <div className="flex min-h-screen bg-gray-50">
      {/* Mobile sidebar backdrop */}
      {sidebarOpen && (
        <div
          className="fixed inset-0 z-40 bg-black bg-opacity-50 md:hidden"
          onClick={() => setSidebarOpen(false)}
        />
      )}

      {/* Mobile sidebar */}
      <div
        className={`fixed inset-y-0 left-0 z-50 w-64 transform transition-transform duration-300 ease-in-out md:hidden ${
          sidebarOpen ? 'translate-x-0' : '-translate-x-full'
        }`}
      >
        <div className="flex min-h-0 flex-1 flex-col border-gray-200 border-r bg-white">
          <div className="flex flex-1 flex-col overflow-y-auto pt-5 pb-4">
            <div className="flex flex-shrink-0 items-center justify-between px-4">
              <span className="font-bold text-primary text-xl">📧 Workith Mail</span>
              <button
                onClick={() => setSidebarOpen(false)}
                className="ml-2 text-gray-400 hover:text-gray-600 focus:outline-none md:hidden"
              >
                <svg className="h-6 w-6" fill="none" stroke="currentColor" viewBox="0 0 24 24">
                  <path
                    strokeLinecap="round"
                    strokeLinejoin="round"
                    strokeWidth={2}
                    d="M6 18L18 6M6 6l12 12"
                  />
                </svg>
              </button>
            </div>

            {/* Compose Button */}
            <div className="mt-5 px-2">
              <Link
                to="/compose"
                onClick={() => setSidebarOpen(false)}
                className="flex w-full items-center justify-center rounded-md border border-transparent bg-blue-600 px-4 py-2 font-medium text-sm text-white shadow-sm hover:bg-blue-700 focus:outline-none focus:ring-2 focus:ring-blue-500 focus:ring-offset-2"
              >
                ✍️ {tMail('compose')}
              </Link>
            </div>

            <nav className="mt-5 flex-1 space-y-1 px-2">
              {navigation.map((item) => {
                const isActive = location.pathname === item.href
                return (
                  <Link
                    key={item.name}
                    to={item.href}
                    onClick={() => setSidebarOpen(false)}
                    className={`group flex items-center rounded-md px-2 py-2 font-medium text-sm transition-colors ${
                      isActive
                        ? 'border-blue-500 border-r-2 bg-blue-100 text-blue-700'
                        : 'text-gray-600 hover:bg-gray-50 hover:text-gray-900'
                    }`}
                  >
                    <span className="mr-3 text-lg">{item.icon}</span>
                    {item.name}
                  </Link>
                )
              })}
            </nav>

            {/* 연결 상태 표시 */}
            <div className="mb-4 px-2">
              <ConnectionStatus />
            </div>
          </div>
          <div className="flex flex-shrink-0 border-gray-200 border-t p-4">
            <div className="flex w-full items-center">
              <div className="mr-3 flex h-8 w-8 items-center justify-center rounded-full bg-gradient-to-r from-blue-400 to-purple-500">
                <span className="font-medium text-sm text-white">
                  {user?.name?.charAt(0)?.toUpperCase() || '?'}
                </span>
              </div>
                             <div className="min-w-0 flex-1">
                 <p className="truncate font-medium text-gray-900 text-sm">
                   {user?.name || tUser('unknownUser')}
                 </p>
                 <p className="truncate text-gray-500 text-xs">{user?.email || tUser('noEmail')}</p>
               </div>
               <button
                 onClick={handleLogout}
                 className="ml-2 text-gray-400 hover:text-gray-600 focus:outline-none"
                 title={tUser('logout')}
               >
                 <svg className="h-5 w-5" fill="none" stroke="currentColor" viewBox="0 0 24 24">
                   <path
                     strokeLinecap="round"
                     strokeLinejoin="round"
                     strokeWidth={2}
                     d="M17 16l4-4m0 0l-4-4m4 4H7m6 4v1a3 3 0 01-3 3H6a3 3 0 01-3-3V7a3 3 0 013-3h4a3 3 0 013 3v1"
                   />
                 </svg>
               </button>
             </div>
           </div>
         </div>
       </div>

       {/* Desktop Sidebar */}
      <div className="hidden md:fixed md:inset-y-0 md:flex md:w-64 md:flex-col">
        <div className="flex min-h-0 flex-1 flex-col border-gray-200 border-r bg-white">
          <div className="flex flex-1 flex-col overflow-y-auto pt-5 pb-4">
            <div className="flex flex-shrink-0 items-center px-4">
              <span className="font-bold text-primary text-xl">📧 Workith Mail</span>
            </div>

            {/* Compose Button */}
            <div className="mt-5 px-2">
              <Link
                to="/compose"
                className="flex w-full items-center justify-center rounded-md border border-transparent bg-blue-600 px-4 py-2 font-medium text-sm text-white shadow-sm hover:bg-blue-700 focus:outline-none focus:ring-2 focus:ring-blue-500 focus:ring-offset-2"
              >
                ✍️ {tMail('compose')}
              </Link>
            </div>

            <nav className="mt-5 flex-1 space-y-1 px-2">
              {navigation.map((item) => {
                const isActive = location.pathname === item.href
                return (
                  <Link
                    key={item.name}
                    to={item.href}
                    className={`group flex items-center rounded-md px-2 py-2 font-medium text-sm transition-colors ${
                      isActive
                        ? 'border-blue-500 border-r-2 bg-blue-100 text-blue-700'
                        : 'text-gray-600 hover:bg-gray-50 hover:text-gray-900'
                    }`}
                  >
                    <span className="mr-3 text-lg">{item.icon}</span>
                    {item.name}
                  </Link>
                )
              })}
            </nav>

            {/* 연결 상태 표시 */}
            <div className="mb-4 px-2">
              <ConnectionStatus />
            </div>
          </div>
          <div className="flex flex-shrink-0 border-gray-200 border-t p-4">
            <div className="flex w-full items-center">
              <div className="mr-3 flex h-8 w-8 items-center justify-center rounded-full bg-gradient-to-r from-blue-400 to-purple-500">
                <span className="font-medium text-sm text-white">
                  {user?.name?.charAt(0)?.toUpperCase() || '?'}
                </span>
              </div>
              <div className="min-w-0 flex-1">
                <p className="truncate font-medium text-gray-900 text-sm">
                  {user?.name || tUser('unknownUser')}
                </p>
                <p className="truncate text-gray-500 text-xs">{user?.email || tUser('noEmail')}</p>
              </div>
              <button
                onClick={handleLogout}
                className="ml-2 text-gray-400 hover:text-gray-600 focus:outline-none"
                title={tUser('logout')}
              >
                <svg className="h-5 w-5" fill="none" stroke="currentColor" viewBox="0 0 24 24">
                  <path
                    strokeLinecap="round"
                    strokeLinejoin="round"
                    strokeWidth={2}
                    d="M17 16l4-4m0 0l-4-4m4 4H7m6 4v1a3 3 0 01-3 3H6a3 3 0 01-3-3V7a3 3 0 013-3h4a3 3 0 013 3v1"
                  />
                </svg>
              </button>
            </div>
          </div>
        </div>
      </div>

      {/* Main content */}
      <div className="flex flex-1 flex-col md:pl-64">
        {/* Top Header */}
        <div className="sticky top-0 z-10 border-gray-200 border-b bg-white shadow-sm">
          <div className="flex h-16 items-center justify-between px-4 sm:px-6">
            {/* Mobile menu button */}
            <button
              type="button"
              className="-ml-0.5 -mt-0.5 inline-flex h-12 w-12 items-center justify-center rounded-md text-gray-500 hover:text-gray-900 focus:outline-none focus:ring-2 focus:ring-primary focus:ring-inset md:hidden"
              onClick={() => setSidebarOpen(!sidebarOpen)}
            >
              <span className="sr-only">Open sidebar</span>
              <svg
                className="h-6 w-6"
                xmlns="http://www.w3.org/2000/svg"
                fill="none"
                viewBox="0 0 24 24"
                strokeWidth={2}
                stroke="currentColor"
              >
                <path strokeLinecap="round" strokeLinejoin="round" d="M4 6h16M4 12h16M4 18h16" />
              </svg>
            </button>

            {/* Page title - Optional */}
            <div className="hidden flex-1 md:block">
              <h1 className="font-medium text-gray-900 text-lg">{/* 페이지별 타이틀 */}</h1>
            </div>

            {/* Notification Center */}
            <div className="flex items-center space-x-4">
              <LanguageSelector />
              <NotificationCenter />
            </div>
          </div>
        </div>

        <main className="flex-1">
          <div className="py-6">
            <div className="mx-auto max-w-7xl px-4 sm:px-6 md:px-8">{children}</div>
          </div>
        </main>
      </div>
    </div>
  )
}
