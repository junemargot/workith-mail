import type React from 'react'
import { useEffect, useState } from 'react'
import LoadingSpinner from '../components/ui/LoadingSpinner'
import { type MailTemplate, TemplateCategory } from '../services/templateApi'
import { useTemplateStore } from '../stores/templateStore'

const TemplatesPage: React.FC = () => {
  const {
    categories,
    templates,
    popularTemplates,
    searchResults,
    isLoading,
    error,
    pagination,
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
  }, [])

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
    } catch (error) {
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
    } catch (error) {
      // 에러는 스토어에서 처리됨
    }
  }

  const handleDeleteTemplate = async (templateId: string) => {
    if (confirm('정말로 이 템플릿을 삭제하시겠습니까?')) {
      try {
        await deleteTemplate(templateId)
      } catch (error) {
        // 에러는 스토어에서 처리됨
      }
    }
  }

  const filteredTemplates = searchResults.length > 0 ? searchResults : templates

  if (isLoading && templates.length === 0) {
    return (
      <div className="flex justify-center items-center h-64">
        <LoadingSpinner />
      </div>
    )
  }

  return (
    <div className="p-6">
      <div className="mb-6">
        <h1 className="text-2xl font-bold text-gray-900 mb-4">메일 템플릿 관리</h1>

        {/* 에러 메시지 */}
        {error && (
          <div className="mb-4 p-4 bg-red-50 border border-red-200 rounded-md">
            <div className="flex">
              <div className="ml-3">
                <p className="text-sm text-red-700">{error}</p>
                <button
                  onClick={clearError}
                  className="text-sm text-red-600 underline hover:text-red-500"
                >
                  닫기
                </button>
              </div>
            </div>
          </div>
        )}

        {/* 액션 버튼들 */}
        <div className="flex justify-between items-center mb-6">
          <div className="flex space-x-4">
            <button
              onClick={() => setShowCategoryModal(true)}
              className="px-4 py-2 bg-blue-600 text-white rounded-md hover:bg-blue-700"
            >
              카테고리 추가
            </button>
            <button
              onClick={() => setShowTemplateModal(true)}
              className="px-4 py-2 bg-green-600 text-white rounded-md hover:bg-green-700"
            >
              템플릿 추가
            </button>
          </div>

          {/* 검색 */}
          <div className="flex space-x-2">
            <input
              type="text"
              value={searchKeyword}
              onChange={(e) => setSearchKeyword(e.target.value)}
              placeholder="템플릿 검색..."
              className="px-3 py-2 border border-gray-300 rounded-md focus:outline-none focus:ring-1 focus:ring-blue-500"
              onKeyPress={(e) => e.key === 'Enter' && handleSearch()}
            />
            <button
              onClick={handleSearch}
              className="px-4 py-2 bg-gray-600 text-white rounded-md hover:bg-gray-700"
            >
              검색
            </button>
            {searchResults.length > 0 && (
              <button
                onClick={() => {
                  clearSearchResults()
                  setSearchKeyword('')
                }}
                className="px-4 py-2 bg-gray-400 text-white rounded-md hover:bg-gray-500"
              >
                초기화
              </button>
            )}
          </div>
        </div>
      </div>

      <div className="grid grid-cols-1 lg:grid-cols-4 gap-6">
        {/* 사이드바 - 카테고리 */}
        <div className="lg:col-span-1">
          <div className="bg-white p-4 rounded-lg shadow">
            <h3 className="text-lg font-semibold mb-4">카테고리</h3>
            <div className="space-y-2">
              <button
                onClick={() => setSelectedCategory(null)}
                className={`w-full text-left px-3 py-2 rounded-md text-sm ${
                  selectedCategory === null
                    ? 'bg-blue-100 text-blue-700'
                    : 'text-gray-700 hover:bg-gray-100'
                }`}
              >
                전체 ({templates.length})
              </button>
              {categories.map((category) => (
                <button
                  key={category.id}
                  onClick={() => setSelectedCategory(category.id)}
                  className={`w-full text-left px-3 py-2 rounded-md text-sm flex items-center ${
                    selectedCategory === category.id
                      ? 'bg-blue-100 text-blue-700'
                      : 'text-gray-700 hover:bg-gray-100'
                  }`}
                >
                  <div
                    className="w-3 h-3 rounded-full mr-2"
                    style={{ backgroundColor: category.color }}
                  ></div>
                  {category.name} ({category.templateCount})
                </button>
              ))}
            </div>
          </div>

          {/* 인기 템플릿 */}
          <div className="bg-white p-4 rounded-lg shadow mt-6">
            <h3 className="text-lg font-semibold mb-4">인기 템플릿</h3>
            <div className="space-y-2">
              {popularTemplates.slice(0, 5).map((template) => (
                <div key={template.id} className="text-sm">
                  <div className="font-medium text-gray-900 truncate">{template.name}</div>
                  <div className="text-gray-500">사용횟수: {template.usageCount}</div>
                </div>
              ))}
            </div>
          </div>
        </div>

        {/* 메인 콘텐츠 - 템플릿 목록 */}
        <div className="lg:col-span-3">
          <div className="bg-white rounded-lg shadow">
            <div className="p-4 border-b border-gray-200">
              <h3 className="text-lg font-semibold">
                {searchResults.length > 0 ? `검색 결과 (${searchResults.length})` : '템플릿 목록'}
              </h3>
            </div>

            <div className="divide-y divide-gray-200">
              {filteredTemplates.length === 0 ? (
                <div className="p-8 text-center text-gray-500">
                  {searchResults.length === 0 && searchKeyword
                    ? '검색 결과가 없습니다.'
                    : '등록된 템플릿이 없습니다.'}
                </div>
              ) : (
                filteredTemplates.map((template) => (
                  <div key={template.id} className="p-4 hover:bg-gray-50">
                    <div className="flex justify-between items-start">
                      <div className="flex-1">
                        <h4 className="text-lg font-medium text-gray-900">{template.name}</h4>
                        {template.subject && (
                          <p className="text-sm text-gray-600 mt-1">제목: {template.subject}</p>
                        )}
                        <p className="text-sm text-gray-500 mt-2 line-clamp-2">
                          {template.content}
                        </p>

                        <div className="flex items-center mt-3 space-x-4 text-xs text-gray-500">
                          {template.categoryName && (
                            <span className="inline-flex items-center">
                              <div
                                className="w-2 h-2 rounded-full mr-1"
                                style={{ backgroundColor: template.categoryColor }}
                              ></div>
                              {template.categoryName}
                            </span>
                          )}
                          <span>사용: {template.usageCount}회</span>
                          <span>{new Date(template.createdAt).toLocaleDateString()}</span>
                          {template.isShared && (
                            <span className="bg-blue-100 text-blue-700 px-2 py-1 rounded-full">
                              공유됨
                            </span>
                          )}
                        </div>
                      </div>

                      <div className="flex space-x-2 ml-4">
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
                          className="text-blue-600 hover:text-blue-800 text-sm"
                        >
                          수정
                        </button>
                        <button
                          onClick={() => handleDeleteTemplate(template.id)}
                          className="text-red-600 hover:text-red-800 text-sm"
                        >
                          삭제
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
        <div className="fixed inset-0 bg-gray-600 bg-opacity-50 flex items-center justify-center z-50">
          <div className="bg-white p-6 rounded-lg shadow-lg w-96">
            <h3 className="text-lg font-semibold mb-4">카테고리 추가</h3>
            <form onSubmit={handleCreateCategory}>
              <div className="mb-4">
                <label className="block text-sm font-medium text-gray-700 mb-2">카테고리명</label>
                <input
                  type="text"
                  value={categoryForm.name}
                  onChange={(e) => setCategoryForm({ ...categoryForm, name: e.target.value })}
                  className="w-full px-3 py-2 border border-gray-300 rounded-md focus:outline-none focus:ring-1 focus:ring-blue-500"
                  required
                />
              </div>
              <div className="mb-4">
                <label className="block text-sm font-medium text-gray-700 mb-2">설명</label>
                <textarea
                  value={categoryForm.description}
                  onChange={(e) =>
                    setCategoryForm({ ...categoryForm, description: e.target.value })
                  }
                  className="w-full px-3 py-2 border border-gray-300 rounded-md focus:outline-none focus:ring-1 focus:ring-blue-500"
                  rows={3}
                />
              </div>
              <div className="mb-6">
                <label className="block text-sm font-medium text-gray-700 mb-2">색상</label>
                <input
                  type="color"
                  value={categoryForm.color}
                  onChange={(e) => setCategoryForm({ ...categoryForm, color: e.target.value })}
                  className="w-full h-10 border border-gray-300 rounded-md focus:outline-none focus:ring-1 focus:ring-blue-500"
                />
              </div>
              <div className="flex justify-end space-x-2">
                <button
                  type="button"
                  onClick={() => setShowCategoryModal(false)}
                  className="px-4 py-2 text-gray-600 border border-gray-300 rounded-md hover:bg-gray-50"
                >
                  취소
                </button>
                <button
                  type="submit"
                  className="px-4 py-2 bg-blue-600 text-white rounded-md hover:bg-blue-700"
                  disabled={isLoading}
                >
                  {isLoading ? '추가 중...' : '추가'}
                </button>
              </div>
            </form>
          </div>
        </div>
      )}

      {/* 템플릿 추가/수정 모달 */}
      {showTemplateModal && (
        <div className="fixed inset-0 bg-gray-600 bg-opacity-50 flex items-center justify-center z-50">
          <div className="bg-white p-6 rounded-lg shadow-lg w-2xl max-h-[90vh] overflow-y-auto">
            <h3 className="text-lg font-semibold mb-4">
              {editingTemplate ? '템플릿 수정' : '템플릿 추가'}
            </h3>
            <form onSubmit={handleCreateTemplate}>
              <div className="mb-4">
                <label className="block text-sm font-medium text-gray-700 mb-2">템플릿명</label>
                <input
                  type="text"
                  value={templateForm.name}
                  onChange={(e) => setTemplateForm({ ...templateForm, name: e.target.value })}
                  className="w-full px-3 py-2 border border-gray-300 rounded-md focus:outline-none focus:ring-1 focus:ring-blue-500"
                  required
                />
              </div>
              <div className="mb-4">
                <label className="block text-sm font-medium text-gray-700 mb-2">카테고리</label>
                <select
                  value={templateForm.categoryId}
                  onChange={(e) => setTemplateForm({ ...templateForm, categoryId: e.target.value })}
                  className="w-full px-3 py-2 border border-gray-300 rounded-md focus:outline-none focus:ring-1 focus:ring-blue-500"
                >
                  <option value="">카테고리 선택</option>
                  {categories.map((category) => (
                    <option key={category.id} value={category.id}>
                      {category.name}
                    </option>
                  ))}
                </select>
              </div>
              <div className="mb-4">
                <label className="block text-sm font-medium text-gray-700 mb-2">메일 제목</label>
                <input
                  type="text"
                  value={templateForm.subject}
                  onChange={(e) => setTemplateForm({ ...templateForm, subject: e.target.value })}
                  className="w-full px-3 py-2 border border-gray-300 rounded-md focus:outline-none focus:ring-1 focus:ring-blue-500"
                  placeholder="{{name}}님께 안내드립니다."
                />
              </div>
              <div className="mb-4">
                <label className="block text-sm font-medium text-gray-700 mb-2">메일 본문</label>
                <textarea
                  value={templateForm.content}
                  onChange={(e) => setTemplateForm({ ...templateForm, content: e.target.value })}
                  className="w-full px-3 py-2 border border-gray-300 rounded-md focus:outline-none focus:ring-1 focus:ring-blue-500"
                  rows={10}
                  placeholder="안녕하세요 {{name}}님,&#10;&#10;{{content}}&#10;&#10;감사합니다."
                  required
                />
                <p className="text-xs text-gray-500 mt-1">
                  변수 사용법: {'{{name}}'}, {'{{date}}'}, {'{{company}}'} 등의 형태로 입력하세요.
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
                  <span className="text-sm text-gray-700">다른 사용자와 공유</span>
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
                  className="px-4 py-2 text-gray-600 border border-gray-300 rounded-md hover:bg-gray-50"
                >
                  취소
                </button>
                <button
                  type="submit"
                  className="px-4 py-2 bg-blue-600 text-white rounded-md hover:bg-blue-700"
                  disabled={isLoading}
                >
                  {isLoading
                    ? editingTemplate
                      ? '수정 중...'
                      : '추가 중...'
                    : editingTemplate
                      ? '수정'
                      : '추가'}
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
