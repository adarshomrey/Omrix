import { create } from 'zustand'

// Last 8 requests ka latency yaad rakhta hai (chart ke liye)
export const useLatencyStore = create((set) => ({
  points: [],
  addPoint: (p) =>
    set((s) => ({ points: [...s.points, p].slice(-8) })),
}))