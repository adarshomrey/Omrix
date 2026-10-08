import { create } from 'zustand'

// Last 50 requests ka structured log (logs table ke liye)
export const useRequestLogStore = create((set) => ({
  entries: [],
  addEntry: (e) =>
    set((s) => ({
      entries: [{ id: Date.now() + Math.random(), time: new Date(), ...e }, ...s.entries].slice(0, 50),
    })),
  clear: () => set({ entries: [] }),
}))