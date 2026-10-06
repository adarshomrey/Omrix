import { create } from 'zustand'
import { persist } from 'zustand/middleware'
import { DEFAULT_MODEL, isValidModel } from '../lib/models'

export const useSettingsStore = create(
  persist(
    (set) => ({
      theme: 'dark', // 'dark' | 'light' | 'system'
      setTheme: (theme) => set({ theme }),
      model: DEFAULT_MODEL,
      setModel: (model) => set({ model: isValidModel(model) ? model : DEFAULT_MODEL }),
    }),
    {
      name: 'omrix_settings',
      merge: (persisted, current) => {
        const merged = { ...current, ...(persisted || {}) }
        if (!isValidModel(merged.model)) merged.model = DEFAULT_MODEL
        return merged
      },
    }
  )
)