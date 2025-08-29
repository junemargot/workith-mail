import { type ClassValue, clsx } from 'clsx'
import { twMerge } from 'tailwind-merge'
import i18next from 'i18next'

export function cn(...inputs: ClassValue[]) {
  return twMerge(clsx(inputs))
}

export function formatDate(date: string | Date): string {
  const d = new Date(date)
  const now = new Date()
  const diffTime = now.getTime() - d.getTime()
  const diffDays = Math.floor(diffTime / (1000 * 60 * 60 * 24))
  
  // Get current locale from i18next
  const currentLocale = i18next.language === 'ko' ? 'ko-KR' : 'en-US'

  if (diffDays === 0) {
    return d.toLocaleTimeString(currentLocale, {
      hour: '2-digit',
      minute: '2-digit',
    })
  } else if (diffDays === 1) {
    return i18next.t('ui.date.yesterday')
  } else if (diffDays < 7) {
    return i18next.t('ui.date.daysAgo', { count: diffDays })
  } else {
    return d.toLocaleDateString(currentLocale, {
      year: 'numeric',
      month: 'long',
      day: 'numeric',
    })
  }
}

export function formatFileSize(bytes: number): string {
  const sizes = ['Bytes', 'KB', 'MB', 'GB']
  if (bytes === 0) return '0 Byte'
  const i = Math.floor(Math.log(bytes) / Math.log(1024))
  return `${Math.round((bytes / 1024 ** i) * 100) / 100} ${sizes[i]}`
}

export function truncateText(text: string, maxLength: number): string {
  if (text.length <= maxLength) return text
  return `${text.slice(0, maxLength)}...`
}

export function validateEmail(email: string): boolean {
  const emailRegex = /^[^\s@]+@[^\s@]+\.[^\s@]+$/
  return emailRegex.test(email)
}

export function generateId(): string {
  return Math.random().toString(36).substring(2, 15) + Math.random().toString(36).substring(2, 15)
}
