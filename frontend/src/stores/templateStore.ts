import { create } from 'zustand';
import { devtools } from 'zustand/middleware';
import * as templateApi from '../services/templateApi';
import { useAuthStore } from './authStore';

interface TemplateStore {
  // 상태
  categories: templateApi.TemplateCategory[];
  templates: templateApi.MailTemplate[];
  currentTemplate: templateApi.MailTemplate | null;
  popularTemplates: templateApi.MailTemplate[];
  searchResults: templateApi.MailTemplate[];
  isLoading: boolean;
  error: string | null;

  // 페이징 상태
  pagination: {
    totalElements: number;
    totalPages: number;
    size: number;
    number: number;
  };

  // 액션
  loadCategories: () => Promise<void>;
  loadTemplates: (page?: number, size?: number) => Promise<void>;
  loadTemplatesByCategory: (categoryId: string) => Promise<void>;
  loadPopularTemplates: (limit?: number) => Promise<void>;
  searchTemplates: (keyword: string) => Promise<void>;
  loadTemplate: (templateId: string) => Promise<void>;
  
  createCategory: (data: templateApi.CreateCategoryRequest) => Promise<templateApi.TemplateCategory>;
  updateCategory: (categoryId: string, data: templateApi.CreateCategoryRequest) => Promise<void>;
  deleteCategory: (categoryId: string) => Promise<void>;
  
  createTemplate: (data: templateApi.CreateTemplateRequest) => Promise<templateApi.MailTemplate>;
  updateTemplate: (templateId: string, data: templateApi.CreateTemplateRequest) => Promise<void>;
  deleteTemplate: (templateId: string) => Promise<void>;
  
  useTemplate: (data: templateApi.UseTemplateRequest) => Promise<templateApi.UseTemplateResponse>;
  
  // 유틸리티
  clearError: () => void;
  clearSearchResults: () => void;
}

export const useTemplateStore = create<TemplateStore>()(
  devtools(
    (set, get) => ({
      // 초기 상태
      categories: [],
      templates: [],
      currentTemplate: null,
      popularTemplates: [],
      searchResults: [],
      isLoading: false,
      error: null,
      pagination: {
        totalElements: 0,
        totalPages: 0,
        size: 20,
        number: 0,
      },

      // 카테고리 로드
      loadCategories: async () => {
        try {
          set({ isLoading: true, error: null });
          const categories = await templateApi.getTemplateCategories();
          set({ categories, isLoading: false });
        } catch (error: any) {
          set({ 
            error: error.response?.data?.message || '카테고리를 불러오는데 실패했습니다.',
            isLoading: false 
          });
        }
      },

      // 템플릿 목록 로드
      loadTemplates: async (page = 0, size = 20) => {
        // 토큰이 없으면 실행하지 않음
        const token = useAuthStore.getState().token;
        if (!token) {
          console.log('No token available, skipping template load');
          return;
        }
        
        try {
          set({ isLoading: true, error: null });
          const result = await templateApi.getTemplates(page, size);
          set({ 
            templates: result.content,
            pagination: {
              totalElements: result.totalElements,
              totalPages: result.totalPages,
              size: result.size,
              number: result.number,
            },
            isLoading: false 
          });
        } catch (error: any) {
          set({ 
            error: error.response?.data?.message || '템플릿을 불러오는데 실패했습니다.',
            isLoading: false 
          });
        }
      },

      // 카테고리별 템플릿 로드
      loadTemplatesByCategory: async (categoryId: string) => {
        try {
          set({ isLoading: true, error: null });
          const templates = await templateApi.getTemplatesByCategory(categoryId);
          set({ templates, isLoading: false });
        } catch (error: any) {
          set({ 
            error: error.response?.data?.message || '카테고리 템플릿을 불러오는데 실패했습니다.',
            isLoading: false 
          });
        }
      },

      // 인기 템플릿 로드
      loadPopularTemplates: async (limit = 10) => {
        try {
          set({ isLoading: true, error: null });
          const popularTemplates = await templateApi.getPopularTemplates(limit);
          set({ popularTemplates, isLoading: false });
        } catch (error: any) {
          set({ 
            error: error.response?.data?.message || '인기 템플릿을 불러오는데 실패했습니다.',
            isLoading: false 
          });
        }
      },

      // 템플릿 검색
      searchTemplates: async (keyword: string) => {
        try {
          set({ isLoading: true, error: null });
          const searchResults = await templateApi.searchTemplates(keyword);
          set({ searchResults, isLoading: false });
        } catch (error: any) {
          set({ 
            error: error.response?.data?.message || '템플릿 검색에 실패했습니다.',
            isLoading: false 
          });
        }
      },

      // 템플릿 상세 로드
      loadTemplate: async (templateId: string) => {
        try {
          set({ isLoading: true, error: null });
          const template = await templateApi.getTemplate(templateId);
          set({ currentTemplate: template, isLoading: false });
        } catch (error: any) {
          set({ 
            error: error.response?.data?.message || '템플릿을 불러오는데 실패했습니다.',
            isLoading: false 
          });
        }
      },

      // 카테고리 생성
      createCategory: async (data: templateApi.CreateCategoryRequest) => {
        try {
          set({ isLoading: true, error: null });
          const newCategory = await templateApi.createTemplateCategory(data);
          set(state => ({ 
            categories: [...state.categories, newCategory],
            isLoading: false 
          }));
          return newCategory;
        } catch (error: any) {
          const errorMessage = error.response?.data?.message || '카테고리 생성에 실패했습니다.';
          set({ error: errorMessage, isLoading: false });
          throw new Error(errorMessage);
        }
      },

      // 카테고리 수정
      updateCategory: async (categoryId: string, data: templateApi.CreateCategoryRequest) => {
        try {
          set({ isLoading: true, error: null });
          const updatedCategory = await templateApi.updateTemplateCategory(categoryId, data);
          set(state => ({
            categories: state.categories.map(cat => 
              cat.id === categoryId ? updatedCategory : cat
            ),
            isLoading: false
          }));
        } catch (error: any) {
          const errorMessage = error.response?.data?.message || '카테고리 수정에 실패했습니다.';
          set({ error: errorMessage, isLoading: false });
          throw new Error(errorMessage);
        }
      },

      // 카테고리 삭제
      deleteCategory: async (categoryId: string) => {
        try {
          set({ isLoading: true, error: null });
          await templateApi.deleteTemplateCategory(categoryId);
          set(state => ({
            categories: state.categories.filter(cat => cat.id !== categoryId),
            isLoading: false
          }));
        } catch (error: any) {
          const errorMessage = error.response?.data?.message || '카테고리 삭제에 실패했습니다.';
          set({ error: errorMessage, isLoading: false });
          throw new Error(errorMessage);
        }
      },

      // 템플릿 생성
      createTemplate: async (data: templateApi.CreateTemplateRequest) => {
        try {
          set({ isLoading: true, error: null });
          const newTemplate = await templateApi.createTemplate(data);
          set(state => {
            // 카테고리 카운트 업데이트
            const updatedCategories = state.categories.map(cat => {
              if (cat.id === newTemplate.categoryId) {
                return { ...cat, templateCount: cat.templateCount + 1 };
              }
              return cat;
            });
            
            return { 
              templates: [newTemplate, ...state.templates],
              categories: updatedCategories,
              isLoading: false 
            };
          });
          return newTemplate;
        } catch (error: any) {
          const errorMessage = error.response?.data?.message || '템플릿 생성에 실패했습니다.';
          set({ error: errorMessage, isLoading: false });
          throw new Error(errorMessage);
        }
      },

      // 템플릿 수정
      updateTemplate: async (templateId: string, data: templateApi.CreateTemplateRequest) => {
        try {
          set({ isLoading: true, error: null });
          const updatedTemplate = await templateApi.updateTemplate(templateId, data);
          set(state => {
            const oldTemplate = state.templates.find(t => t.id === templateId);
            
            // 카테고리가 변경된 경우 카운트 업데이트
            let updatedCategories = state.categories;
            if (oldTemplate && oldTemplate.categoryId !== updatedTemplate.categoryId) {
              updatedCategories = state.categories.map(cat => {
                if (cat.id === oldTemplate.categoryId) {
                  // 이전 카테고리 카운트 감소
                  return { ...cat, templateCount: Math.max(0, cat.templateCount - 1) };
                }
                if (cat.id === updatedTemplate.categoryId) {
                  // 새 카테고리 카운트 증가
                  return { ...cat, templateCount: cat.templateCount + 1 };
                }
                return cat;
              });
            }
            
            return {
              templates: state.templates.map(template => 
                template.id === templateId ? updatedTemplate : template
              ),
              categories: updatedCategories,
              currentTemplate: state.currentTemplate?.id === templateId ? updatedTemplate : state.currentTemplate,
              isLoading: false
            };
          });
        } catch (error: any) {
          const errorMessage = error.response?.data?.message || '템플릿 수정에 실패했습니다.';
          set({ error: errorMessage, isLoading: false });
          throw new Error(errorMessage);
        }
      },

      // 템플릿 삭제
      deleteTemplate: async (templateId: string) => {
        try {
          set({ isLoading: true, error: null });
          
          // 삭제할 템플릿 정보 가져오기 (카테고리 카운트 업데이트용)
          const templateToDelete = get().templates.find(t => t.id === templateId);
          
          await templateApi.deleteTemplate(templateId);
          
          set(state => {
            // 카테고리 카운트 업데이트
            let updatedCategories = state.categories;
            if (templateToDelete && templateToDelete.categoryId) {
              updatedCategories = state.categories.map(cat => {
                if (cat.id === templateToDelete.categoryId) {
                  return { ...cat, templateCount: Math.max(0, cat.templateCount - 1) };
                }
                return cat;
              });
            }
            
            return {
              templates: state.templates.filter(template => template.id !== templateId),
              categories: updatedCategories,
              currentTemplate: state.currentTemplate?.id === templateId ? null : state.currentTemplate,
              isLoading: false
            };
          });
        } catch (error: any) {
          const errorMessage = error.response?.data?.message || '템플릿 삭제에 실패했습니다.';
          set({ error: errorMessage, isLoading: false });
          throw new Error(errorMessage);
        }
      },

      // 템플릿 사용
      useTemplate: async (data: templateApi.UseTemplateRequest) => {
        try {
          set({ isLoading: true, error: null });
          const result = await templateApi.useTemplate(data);
          
          // 사용 횟수 업데이트 (로컬 상태)
          set(state => ({
            templates: state.templates.map(template => 
              template.id === data.templateId 
                ? { ...template, usageCount: template.usageCount + 1 }
                : template
            ),
            isLoading: false
          }));
          
          return result;
        } catch (error: any) {
          const errorMessage = error.response?.data?.message || '템플릿 사용에 실패했습니다.';
          set({ error: errorMessage, isLoading: false });
          throw new Error(errorMessage);
        }
      },

      // 유틸리티
      clearError: () => set({ error: null }),
      clearSearchResults: () => set({ searchResults: [] }),
    }),
    {
      name: 'template-store',
    }
  )
);