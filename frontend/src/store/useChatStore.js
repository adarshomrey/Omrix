import { create } from 'zustand'
import { persist } from 'zustand/middleware'

export function groupLabel(ts) {
  const now = new Date()
  const d = new Date(ts)
  const startOfDay = (x) => new Date(x.getFullYear(), x.getMonth(), x.getDate()).getTime()
  const diffDays = Math.round((startOfDay(now) - startOfDay(d)) / 86400000)
  if (diffDays <= 0) return 'Today'
  if (diffDays === 1) return 'Yesterday'
  if (diffDays <= 7) return 'Previous 7 days'
  return 'Older'
}

export const useChatStore = create(
  persist(
    (set, get) => ({
      conversations: [],
      activeId: null,

      createConversation: () => {
        const conv = {
          id: Date.now().toString(36) + Math.random().toString(36).slice(2, 6),
          title: null,
          messages: [],
          createdAt: Date.now(),
          lastActive: Date.now(),
        }
        set((state) => ({
          conversations: [conv, ...state.conversations],
          activeId: conv.id,
        }))
      },

      selectConversation: (id) => set({ activeId: id }),

      deleteConversation: (id) => {
        set((state) => {
          const conversations = state.conversations.filter((c) => c.id !== id)
          const activeId = state.activeId === id ? conversations[0]?.id ?? null : state.activeId
          return { conversations, activeId }
        })
      },

      getActive: () => {
        const state = get()
        return state.conversations.find((c) => c.id === state.activeId) ?? null
      },

      addUserMessage: (prompt) => {
        if (!get().activeId) get().createConversation()
        set((state) => ({
          conversations: state.conversations.map((c) =>
            c.id !== state.activeId
              ? c
              : {
                  ...c,
                  title: c.title ?? (prompt.length > 42 ? prompt.slice(0, 42) + '…' : prompt),
                  lastActive: Date.now(),
                  messages: [...c.messages, { role: 'user', text: prompt }],
                }
          ),
        }))
      },

      appendAssistantMessage: (msg) => {
        set((state) => ({
          conversations: state.conversations.map((c) =>
            c.id !== state.activeId ? c : { ...c, messages: [...c.messages, msg], lastActive: Date.now() }
          ),
        }))
      },
    }),
    { name: 'omrix_conversations_v2' }
  )
)