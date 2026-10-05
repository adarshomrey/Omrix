import { create } from 'zustand'

export const useTerminalStore = create((set) => ({
  lines: [],
  log: (text, kind = '') =>
    set((state) => ({
      lines: [...state.lines.slice(-60), { id: Date.now() + Math.random(), text, kind }],
    })),
}))