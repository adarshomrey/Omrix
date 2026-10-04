import { create } from 'zustand'

export const useToastStore = create((set, get) => ({
  toasts: [],
  push: (message, kind = 'info') => {
    const id = Date.now() + Math.random()
    set((state) => ({ toasts: [...state.toasts, { id, message, kind }] }))
    setTimeout(() => {
      set((state) => ({ toasts: state.toasts.filter((t) => t.id !== id) }))
    }, 2200)
  },
}))