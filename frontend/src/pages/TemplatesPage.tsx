import type React from 'react'
import { useEffect, useState } from 'react'
import { useTranslation } from 'react-i18next'
import LoadingSpinner from '../components/ui/LoadingSpinner'
import type { MailTemplate } from '../services/templateApi'
import { useTemplateStore } from '../stores/templateStore'

const TemplatesPage: React.FC = () => {
  const { t } = useTranslation()
  const {
    categories,
    templates,
    popularTemplates,
    searchResults,
    isLoading,
    error,
    loadCategories,
    loadTemplates,
    loadPopularTemplates,
    searchTemplates,
    clearSearchResults,
    createCategory,
    createTemplate,
    updateTemplate,
    deleteTemplate,
    clearError,
  } = useTemplateStore()

  const [selectedCategory, setSelectedCategory] = useState<string | null>(null)
  const [searchKeyword, setSearchKeyword] = useState('')
  const [showCategoryModal, setShowCategoryModal] = useState(false)
  const [showTemplateModal, setShowTemplateModal] = useState(false)
  const [editingTemplate, setEditingTemplate] = useState<MailTemplate | null>(null)

  // 폼 상태
  const [categoryForm, setCategoryForm] = useState({
    name: '',
    description: '',
    color: '#3B82F6',
  })

  const [templateForm, setTemplateForm] = useState({
    name: '',
    subject: '',
    content: '',
    categoryId: '',
    isShared: false,
  })

  useEffect(() => {
    loadCategories()
    loadTemplates()
    loadPopularTemplates()
  }, [loadCategories, loadPopularTemplates, loadTemplates])

  const handleSearch = async () => {
    if (searchKeyword.trim()) {
      await searchTemplates(searchKeyword)
    } else {
      clearSearchResults()
    }
  }

  const handleCreateCategory = async (e: React.FormEvent) => {
    e.preventDefault()
    try {
      await createCategory(categoryForm)
      setShowCategoryModal(false)
      setCategoryForm({ name: '', description: '', color: '#3B82F6' })
    } catch (_error) {
      // 에러는 스토어에서 처리됨
    }
  }

  const handleCreateTemplate = async (e: React.FormEvent) => {
    e.preventDefault()
    try {
      if (editingTemplate) {
        // 수정 모드
        await updateTemplate(editingTemplate.id, templateForm)
      } else {
        // 생성 모드
        await createTemplate(templateForm)
      }
      setShowTemplateModal(false)
      setTemplateForm({ name: '', subject: '', content: '', categoryId: '', isShared: false })
      setEditingTemplate(null)
    } catch (_error) {
      // 에러는 스토어에서 처리됨
    }
  }

  const handleDeleteTemplate = async (templateId: string) => {
    if (confirm(t('templatesPage.confirmDelete'))) {
      try {
        await deleteTemplate(templateId)
      } catch (_error) {
        // 에러는 스토어에서 처리됨
      }
    }
  }

  const filteredTemplates = searchResults.length > 0 ? searchResults : templates

  if (isLoading && templates.length === 0) {
    return (
      <div className="flex h-64 items-center justify-center">
        <LoadingSpinner />
      </div>
    )
  }

  return (
    <div className="p-6">
      <div className="mb-6">
        <h1 className="mb-4 font-bold text-2xl text-gray-900">{t('templatesPage.title')}</h1>

        {/* 에러 메시지 */}
        {error && (
          <div className="mb-4 rounded-md border border-red-200 bg-red-50 p-4">
            <div className="flex">
              <div className="ml-3">
                <p className="text-red-700 text-sm">{error}</p>
                <button
                  onClick={clearError}
                  className="text-red-600 text-sm underline hover:text-red-500"
                >
                  {t('common.close')}
                </button>
              </div>
            </div>
          </div>
        )}

        {/* 액션 버튼들 */}
        <div className="mb-6 flex items-center justify-between">
          <div className="flex space-x-4">
            <button
              onClick={() => setShowCategoryModal(true)}
              className="rounded-md bg-blue-600 px-4 py-2 text-white hover:bg-blue-700"
            >
              {t('templatesPage.createCategory')}
            </button>
            <button
              onClick={() => setShowTemplateModal(true)}
              className="rounded-md bg-green-600 px-4 py-2 text-white hover:bg-green-700"
            >
              {t('templatesPage.createTemplate')}
            </button>
          </div>

          {/* 검색 */}
          <div className="flex space-x-2">
            <input
              type="text"
              value={searchKeyword}
              onChange={(e) => setSearchKeyword(e.target.value)}
              placeholder={t('templatesPage.searchTemplates')}
              className="rounded-md border border-gray-300 px-3 py-2 focus:outline-none focus:ring-1 focus:ring-blue-500"
              onKeyPress={(e) => e.key === 'Enter' && handleSearch()}
            />
            <button
              onClick={handleSearch}
              className="rounded-md bg-gray-600 px-4 py-2 text-white hover:bg-gray-700"
            >
              {t('common.search')}
            </button>
            {searchResults.length > 0 && (
              <button
                onClick={() => {
                  clearSearchResults()
                  setSearchKeyword('')
                }}
                className="rounded-md bg-gray-400 px-4 py-2 text-white hover:bg-gray-500"
              >
                {t('common.reset')}
              </button>
            )}
          </div>
        </div>
      </div>

      <div className="grid grid-cols-1 gap-6 lg:grid-cols-4">
        {/* 사이드바 - 카테고리 */}
        <div className="lg:col-span-1">
          <div className="rounded-lg bg-white p-4 shadow">
            <h3 className="mb-4 font-semibold text-lg">{t('templatesPage.category.title')}</h3>
            <div className="space-y-2">
              <button
                onClick={() => setSelectedCategory(null)}
                className={`w-full rounded-md px-3 py-2 text-left text-sm ${
                  selectedCategory === null
                    ? 'bg-blue-100 text-blue-700'
                    : 'text-gray-700 hover:bg-gray-100'
                }`}
              >
                {t('templatesPage.allTemplates')} ({templates.length})
              </button>
              {categories.map((category) => (
                <button
                  key={category.id}
                  onClick={() => setSelectedCategory(category.id)}
                  className={`flex w-full items-center rounded-md px-3 py-2 text-left text-sm ${
                    selectedCategory === category.id
                      ? 'bg-blue-100 text-blue-700'
                      : 'text-gray-700 hover:bg-gray-100'
                  }`}
                >
                  <div
                    className="mr-2 h-3 w-3 rounded-full"
                    style={{ backgroundColor: category.color }}
                  ></div>
                  {category.name} ({category.templateCount})
                </button>
              ))}
            </div>
          </div>

          {/* 인기 템플릿 */}
          <div className="mt-6 rounded-lg bg-white p-4 shadow">
                         <h3 className="mb-4 font-semibold text-lg">{t('templatesPage.popularTemplates')}</h3>
            <div className="space-y-2">
              {popularTemplates.slice(0, 5).map((template) => (
                <div key={template.id} className="text-sm">
                  <div className="truncate font-medium text-gray-900">{template.name}</div>
                                     <div className="text-gray-500">{t('templatesPage.usageCount')}: {template.usageCount}</div>
                </div>
              ))}
            </div>
          </div>
        </div>

        {/* 메인 콘텐츠 - 템플릿 목록 */}
        <div className="lg:col-span-3">
          <div className="rounded-lg bg-white shadow">
            <div className="border-gray-200 border-b p-4">
              <h3 className="font-semibold text-lg">
                                 {searchResults.length > 0 ? `${t('templatesPage.searchResults')} (${searchResults.length})` : t('templatesPage.templateList')}
              </h3>
            </div>

            <div className="divide-y divide-gray-200">
              {filteredTemplates.length === 0 ? (
                <div className="p-8 text-center text-gray-500">
                                     {searchResults.length === 0 && searchKeyword
                     ? t('templatesPage.noSearchResults')
                     : t('templatesPage.noTemplates')}
                </div>
              ) : (
                filteredTemplates.map((template) => (
                  <div key={template.id} className="p-4 hover:bg-gray-50">
                    <div className="flex items-start justify-between">
                      <div className="flex-1">
                        <h4 className="font-medium text-gray-900 text-lg">{template.name}</h4>
                        {template.subject && (
                                                     <p className="mt-1 text-gray-600 text-sm">{t('templatesPage.form.subject')}: {template.subject}</p>
                        )}
                        <p className="mt-2 line-clamp-2 text-gray-500 text-sm">
                          {template.content}
                        </p>

                        <div className="mt-3 flex items-center space-x-4 text-gray-500 text-xs">
                          {template.categoryName && (
                            <span className="inline-flex items-center">
                              <div
                                className="mr-1 h-2 w-2 rounded-full"
                                style={{ backgroundColor: template.categoryColor }}
                              ></div>
                              {template.categoryName}
                            </span>
                          )}
                                                     <span>{t('templatesPage.usageCount')}: {template.usageCount}회</span>
                          <span>{new Date(template.createdAt).toLocaleDateString()}</span>
                          {template.isShared && (
                                                         <span className="rounded-full bg-blue-100 px-2 py-1 text-blue-700">
                               {t('templatesPage.shared')}
                             </span>
                          )}
                        </div>
                      </div>

                      <div className="ml-4 flex space-x-2">
                        <button
                          onClick={() => {
                            setEditingTemplate(template)
                            setTemplateForm({
                              name: template.name,
                              subject: template.subject || '',
                              content: template.content,
                              categoryId: template.categoryId || '',
                              isShared: template.isShared,
                            })
                            setShowTemplateModal(true)
                          }}
                          className="text-blue-600 text-sm hover:text-blue-800"
                        >
                                                     {t('common.edit')}
                         </button>
                         <button
                           onClick={() => handleDeleteTemplate(template.id)}
                           className="text-red-600 text-sm hover:text-red-800"
                         >
                           {t('common.delete')}
                        </button>
                      </div>
                    </div>
                  </div>
                ))
              )}
            </div>
          </div>
        </div>
      </div>

      {/* 카테고리 추가 모달 */}
      {showCategoryModal && (
        <div className="fixed inset-0 z-50 flex items-center justify-center bg-gray-600 bg-opacity-50">
          <div className="w-96 rounded-lg bg-white p-6 shadow-lg">
                         <h3 className="mb-4 font-semibold text-lg">{t('templatesPage.createCategory')}</h3>
            <form onSubmit={handleCreateCategory}>
              <div className="mb-4">
                                 <label className="mb-2 block font-medium text-gray-700 text-sm">{t('templatesPage.category.name')}</label>
                <input
                  type="text"
                  value={categoryForm.name}
                  onChange={(e) => setCategoryForm({ ...categoryForm, name: e.target.value })}
                  className="w-full rounded-md border border-gray-300 px-3 py-2 focus:outline-none focus:ring-1 focus:ring-blue-500"
                  required
                />
              </div>
              <div className="mb-4">
                                 <label className="mb-2 block font-medium text-gray-700 text-sm">{t('templatesPage.category.description')}</label>
                <textarea
                  value={categoryForm.description}
                  onChange={(e) =>
                    setCategoryForm({ ...categoryForm, description: e.target.value })
                  }
                  className="w-full rounded-md border border-gray-300 px-3 py-2 focus:outline-none focus:ring-1 focus:ring-blue-500"
                  rows={3}
                />
              </div>
              <div className="mb-6">
                                 <label className="mb-2 block font-medium text-gray-700 text-sm">{t('templatesPage.category.color')}</label>
                <input
                  type="color"
                  value={categoryForm.color}
                  onChange={(e) => setCategoryForm({ ...categoryForm, color: e.target.value })}
                  className="h-10 w-full rounded-md border border-gray-300 focus:outline-none focus:ring-1 focus:ring-blue-500"
                />
              </div>
              <div className="flex justify-end space-x-2">
                <button
                  type="button"
                  onClick={() => setShowCategoryModal(false)}
                  className="rounded-md border border-gray-300 px-4 py-2 text-gray-600 hover:bg-gray-50"
                >
                                     {t('common.cancel')}
                 </button>
                 <button
                   type="submit"
                   className="rounded-md bg-blue-600 px-4 py-2 text-white hover:bg-blue-700"
                   disabled={isLoading}
                 >
                   {isLoading ? t('templatesPage.adding') : t('templatesPage.add')}
                </button>
              </div>
            </form>
          </div>
        </div>
      )}

      {/* 템플릿 추가/수정 모달 */}
      {showTemplateModal && (
        <div className="fixed inset-0 z-50 flex items-center justify-center bg-gray-600 bg-opacity-50">
          <div className="max-h-[90vh] w-2xl overflow-y-auto rounded-lg bg-white p-6 shadow-lg">
            <h3 className="mb-4 font-semibold text-lg">
              {editingTemplate ? t('templatesPage.editTemplate') : t('templatesPage.createTemplate')}
            </h3>
            <form onSubmit={handleCreateTemplate}>
              <div className="mb-4">
                <label className="mb-2 block font-medium text-gray-700 text-sm">{t('templatesPage.form.name')}</label>
                <input
                  type="text"
                  value={templateForm.name}
                  onChange={(e) => setTemplateForm({ ...templateForm, name: e.target.value })}
                  className="w-full rounded-md border border-gray-300 px-3 py-2 focus:outline-none focus:ring-1 focus:ring-blue-500"
                  required
                />
              </div>
              <div className="mb-4">
                <label className="mb-2 block font-medium text-gray-700 text-sm">{t('templatesPage.form.category')}</label>
                <select
                  value={templateForm.categoryId}
                  onChange={(e) => setTemplateForm({ ...templateForm, categoryId: e.target.value })}
                  className="w-full rounded-md border border-gray-300 px-3 py-2 focus:outline-none focus:ring-1 focus:ring-blue-500"
                >
                  <option value="">{t('templatesPage.category.selectCategory')}</option>
                  {categories.map((category) => (
                    <option key={category.id} value={category.id}>
                      {category.name}
                    </option>
                  ))}
                </select>
              </div>
              <div className="mb-4">
                <label className="mb-2 block font-medium text-gray-700 text-sm">{t('templatesPage.form.subject')}</label>
                <input
                  type="text"
                  value={templateForm.subject}
                  onChange={(e) => setTemplateForm({ ...templateForm, subject: e.target.value })}
                  className="w-full rounded-md border border-gray-300 px-3 py-2 focus:outline-none focus:ring-1 focus:ring-blue-500"
                  placeholder="{{name}}님께 안내드립니다."
                />
              </div>
              <div className="mb-4">
                <label className="mb-2 block font-medium text-gray-700 text-sm">{t('templatesPage.form.content')}</label>
                <textarea
                  value={templateForm.content}
                  onChange={(e) => setTemplateForm({ ...templateForm, content: e.target.value })}
                  className="w-full rounded-md border border-gray-300 px-3 py-2 focus:outline-none focus:ring-1 focus:ring-blue-500"
                  rows={10}
                  placeholder="안녕하세요 {{name}}님,&#10;&#10;{{content}}&#10;&#10;감사합니다."
                  required
                />
                <p className="mt-1 text-gray-500 text-xs">
                  {t('templatesPage.form.variableUsage')}
                </p>
              </div>
              <div className="mb-6">
                <label className="flex items-center">
                  <input
                    type="checkbox"
                    checked={templateForm.isShared}
                    onChange={(e) =>
                      setTemplateForm({ ...templateForm, isShared: e.target.checked })
                    }
                    className="mr-2"
                  />
                  <span className="text-gray-700 text-sm">{t('templatesPage.form.isShared')}</span>
                </label>
              </div>
              <div className="flex justify-end space-x-2">
                <button
                  type="button"
                  onClick={() => {
                    setShowTemplateModal(false)
                    setEditingTemplate(null)
                    setTemplateForm({
                      name: '',
                      subject: '',
                      content: '',
                      categoryId: '',
                      isShared: false,
                    })
                  }}
                  className="rounded-md border border-gray-300 px-4 py-2 text-gray-600 hover:bg-gray-50"
                >
                  {t('common.cancel')}
                </button>
                <button
                  type="submit"
                  className="rounded-md bg-blue-600 px-4 py-2 text-white hover:bg-blue-700"
                  disabled={isLoading}
                >
                  {isLoading
                    ? editingTemplate
                      ? t('templatesPage.editing')
                      : t('templatesPage.adding')
                    : editingTemplate
                      ? t('templatesPage.edit')
                      : t('templatesPage.add')}
                </button>
              </div>
            </form>
          </div>
        </div>
      )}
    </div>
  )
}

export default TemplatesPage
