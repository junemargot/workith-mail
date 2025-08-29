import i18n from 'i18next'
import { initReactI18next } from 'react-i18next'
import LanguageDetector from 'i18next-browser-languagedetector'

// 한국어 번역 파일들
import koCommon from './locales/ko/common.json'
import koAuth from './locales/ko/auth.json'
import koMail from './locales/ko/mail.json'
import koFilters from './locales/ko/filters.json'
import koTemplates from './locales/ko/templates.json'
import koDashboard from './locales/ko/dashboard.json'
import koSignatures from './locales/ko/signatures.json'
import koConnection from './locales/ko/connection.json'
import koUser from './locales/ko/user.json'
import koNotifications from './locales/ko/notifications.json'
import koCompose from './locales/ko/compose.json'
import koMessageDetail from './locales/ko/messageDetail.json'
import koUi from './locales/ko/ui.json'

// 영어 번역 파일들
import enCommon from './locales/en/common.json'
import enAuth from './locales/en/auth.json'
import enMail from './locales/en/mail.json'
import enFilters from './locales/en/filters.json'
import enTemplates from './locales/en/templates.json'
import enDashboard from './locales/en/dashboard.json'
import enSignatures from './locales/en/signatures.json'
import enConnection from './locales/en/connection.json'
import enUser from './locales/en/user.json'
import enNotifications from './locales/en/notifications.json'
import enCompose from './locales/en/compose.json'
import enMessageDetail from './locales/en/messageDetail.json'
import enUi from './locales/en/ui.json'

// 리소스 구성
const resources = {
  ko: {
    common: koCommon,
    auth: koAuth,
    mail: koMail,
    filters: koFilters,
    templates: koTemplates,
    dashboard: koDashboard,
    signatures: koSignatures,
    connection: koConnection,
    user: koUser,
    notifications: koNotifications,
    compose: koCompose,
    messageDetail: koMessageDetail,
    ui: koUi
  },
  en: {
    common: enCommon,
    auth: enAuth,
    mail: enMail,
    filters: enFilters,
    templates: enTemplates,
    dashboard: enDashboard,
    signatures: enSignatures,
    connection: enConnection,
    user: enUser,
    notifications: enNotifications,
    compose: enCompose,
    messageDetail: enMessageDetail,
    ui: enUi
  }
}

// 환경변수에서 기본 언어 가져오기
const defaultLanguage = import.meta.env.VITE_DEFAULT_LANGUAGE || 'ko'

// i18n 초기화
i18n
  .use(LanguageDetector)
  .use(initReactI18next)
  .init({
    resources,
    lng: defaultLanguage, // 환경변수에서 가져온 기본 언어
    fallbackLng: defaultLanguage, // 폴백 언어도 동일하게 설정
    debug: true, // 개발 환경에서 디버그 활성화
    
    // 네임스페이스 설정
    ns: ['common', 'auth', 'mail', 'filters', 'templates', 'dashboard', 'signatures', 'connection', 'user', 'notifications', 'compose', 'messageDetail', 'ui'],
    defaultNS: 'common',
    
    interpolation: {
      escapeValue: false // React에서 이미 XSS를 방지하므로 false
    },
    
    detection: {
      order: ['localStorage', 'navigator', 'htmlTag'],
      caches: ['localStorage']
    }
  })

export default i18n
