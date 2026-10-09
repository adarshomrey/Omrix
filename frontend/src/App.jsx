import { useEffect, useRef, useState } from 'react'
import { useChatStore, groupLabel } from './store/useChatStore'
import { useSettingsStore } from './store/useSettingsStore'
import { useToastStore } from './store/useToastStore'
import { useTerminalStore } from './store/useTerminalStore'
import { fetchMetrics, callProxy } from './lib/api'
import { MODEL_OPTIONS, modelLabel } from './lib/models'
import { renderMarkdown } from './lib/markdown'
import { Plus, Search, Menu, X, Loader2, Check, Zap, Sparkles, Settings } from 'lucide-react'
import SettingsModal from './components/SettingsModal'
import Toasts from './components/Toasts'
import TerminalPanel from './components/TerminalPanel'
import LatencyChart from './components/LatencyChart'
import { useLatencyStore } from './store/useLatencyStore'
import RequestLogs from './components/RequestLogs'
import { useRequestLogStore } from './store/useRequestLogStore'

const sleep = (ms) => new Promise((r) => setTimeout(r, ms))

const SUGGESTIONS = [
  'Explain semantic caching in one paragraph',
  'What is the capital of Brazil?',
  'Write a haiku about saving tokens',
  'Give me a Python function to reverse a string',
]

function greeting() {
  const h = new Date().getHours()
  if (h < 12) return 'Good morning'
  if (h < 18) return 'Good afternoon'
  return 'Good evening'
}

function useAppliedTheme() {
  const theme = useSettingsStore((s) => s.theme)
  
  useEffect(() => {
    const apply = () => {
      let resolved = theme
      if (theme === 'system') {
        resolved = window.matchMedia('(prefers-color-scheme: light)').matches ? 'light' : 'dark'
      }
      document.documentElement.classList.toggle('light', resolved === 'light')
    }
    apply()
    if (theme === 'system') {
      const mq = window.matchMedia('(prefers-color-scheme: light)')
      mq.addEventListener('change', apply)
      return () => mq.removeEventListener('change', apply)
    }
  }, [theme])
}

function UsageWidget() {
  const [usage, setUsage] = useState({ tokensSavedTotal: 0, cacheHitRatePercent: 0, totalRequests: 0, estimatedCostSavedUsd: 0, projectedSavingsPer1000Usd: 0 })

  useEffect(() => {
    const poll = async () => {
      try {
        setUsage(await fetchMetrics())
      } catch (e) {}
    }
    poll()
    const id = setInterval(poll, 3000)
    return () => clearInterval(id)
  }, [])

  return (
    <div className="mx-3 mt-2 mb-3 p-4 bg-surface border border-border rounded-xl">
      <div className="text-[11px] font-mono uppercase tracking-wide text-muted mb-2">Usage &amp; Savings</div>
      <div className="text-2xl font-mono font-semibold text-gold">{(usage.tokensSavedTotal || 0).toLocaleString()}</div>
      <div className="text-[11px] text-muted mb-2">tokens saved</div>
              <div className="text-xl font-mono font-semibold text-gold mt-1">${(usage.estimatedCostSavedUsd || 0).toFixed(5)}</div>
        <div className="text-[11px] text-muted mb-2">$ saved (estimated)</div>
        <div className="flex justify-between text-xs mt-2">
          <span className="text-muted">Projected / 1000 req</span>
          <span className="font-mono">${(usage.projectedSavingsPer1000Usd || 0).toFixed(2)}</span>
        </div>
      <div className="flex justify-between text-xs mt-2">
        <span className="text-muted">Cache hit rate</span>
        <span className="font-mono">{(usage.cacheHitRatePercent || 0).toFixed(1)}%</span>
      </div>
      <div className="flex justify-between text-xs mt-1">
        <span className="text-muted">Total requests</span>
        <span className="font-mono">{usage.totalRequests || 0}</span>
      </div>
    </div>
  )
}

function ThinkingBox({ pending }) {
  if (!pending) return null

  if (pending.phase === 'waiting') {
    return (
      <div className="flex flex-col items-start">
        <div className="max-w-[78%] bg-surface border border-border rounded-2xl rounded-bl-md px-4 py-3 text-[12.5px] font-mono text-muted flex items-center gap-2">
          <Loader2 size={13} className="animate-spin" /> Thinking…
        </div>
      </div>
    )
  }

  return (
    <div className="flex flex-col items-start">
      <div className="max-w-[78%] bg-surface border border-border rounded-2xl rounded-bl-md px-4 py-3 text-[12.5px] font-mono text-muted space-y-1">
        {pending.steps.map((s, idx) => {
          const isDone = idx < pending.activeStep
          const isActive = idx === pending.activeStep
          const isLast = idx === pending.steps.length - 1
          if (idx > pending.activeStep) return null
          return (
            <div key={idx} className={`flex items-center gap-2 ${isDone ? 'text-text' : ''}`}>
              {isDone && <Check size={13} className="text-gold" />}
              {isActive && !isLast && <Loader2 size={13} className="animate-spin" />}
              {isActive && isLast && (pending.data.source === 'cache' ? <Zap size={13} className="text-gold" /> : <Sparkles size={13} className="text-violet" />)}
              <span>{s}</span>
            </div>
          )
        })}
      </div>
    </div>
  )
}

export default function App() {
    const model = useSettingsStore((s) => s.model)
  const setModel = useSettingsStore((s) => s.setModel)
  useAppliedTheme()
  const toast = useToastStore((s) => s.push)
  const termLog = useTerminalStore((s) => s.log)

  const {
    conversations,
    activeId,
    createConversation,
    selectConversation,
    deleteConversation,
    getActive,
    addUserMessage,
    appendAssistantMessage,
  } = useChatStore()

  const [input, setInput] = useState('')
  const [pending, setPending] = useState(null)
  const [search, setSearch] = useState('')
  const [sidebarOpen, setSidebarOpen] = useState(false)
  const [settingsOpen, setSettingsOpen] = useState(false)
  const searchRef = useRef(null)

  const active = getActive()
  const isSending = pending !== null

  const groups = {}
  const order = ['Today', 'Yesterday', 'Previous 7 days', 'Older']
  conversations
    .filter((c) => !search || (c.title || 'New chat').toLowerCase().includes(search.toLowerCase()))
    .forEach((c) => {
      const g = groupLabel(c.lastActive || c.createdAt)
      groups[g] = groups[g] || []
      groups[g].push(c)
    })

  useEffect(() => {
    const onKey = (e) => {
      if ((e.ctrlKey || e.metaKey) && e.key.toLowerCase() === 'k') {
        e.preventDefault()
        searchRef.current?.focus()
      }
      if ((e.ctrlKey || e.metaKey) && e.shiftKey && e.key.toLowerCase() === 'o') {
        e.preventDefault()
        createConversation()
      }
      if (e.key === 'Escape') {
        setSettingsOpen(false)
      }
    }
    window.addEventListener('keydown', onKey)
    return () => window.removeEventListener('keydown', onKey)
  }, [createConversation])

  async function runExchange(prompt) {
    addUserMessage(prompt)
    setPending({ phase: 'waiting' })
    termLog(`$ POST /proxy "${prompt.length > 40 ? prompt.slice(0, 40) + '…' : prompt}"`)

    let ok, data
    try {
    const result = await callProxy(prompt, model)
      ok = result.ok
      data = result.data
    } catch (err) {
      setPending(null)
      termLog('error      could not reach gateway', 'miss')
      toast('Could not reach the server. Is Omrix running?', 'error')
      appendAssistantMessage({ role: 'assistant', text: 'Could not reach the server. Is Omrix running?', meta: null })
      return
    }

    if (!ok) {
      setPending(null)
      termLog(`error      ${data.error || 'request failed'}`, 'miss')
      toast(data.error || 'Request failed', 'error')
      appendAssistantMessage({ role: 'assistant', text: data.error || 'Something went wrong.', meta: null })
      return
    }

       termLog(`compress   ${data.tokens_original} → ${data.tokens_compressed} tokens`)
    if (data.source === 'cache') {
     termLog(`cache      HIT (${data.match_type || 'semantic'}) · ${data.latency_ms}ms · $0.00`, 'ok')
    } else {
          termLog(`cache      MISS · ${data.model || 'gemini'} ${(data.latency_ms / 1000).toFixed(1)}s`, 'miss')
    }
        useLatencyStore.getState().addPoint({ ms: data.latency_ms, source: data.source })   
        useRequestLogStore.getState().addEntry({ prompt: data.compressed, source: data.source, match_type: data.match_type, model: data.model, latency_ms: data.latency_ms, tokens_original: data.tokens_original, tokens_compressed: data.tokens_compressed })
         
    const preview = data.response.replace(/\n/g, ' ').slice(0, 70)
    termLog(`← 200 OK · response: "${preview}${data.response.length > 70 ? '…' : ''}"`)     
    
    const steps = [
      `Compressing prompt (${data.tokens_original ?? '?'} → ${data.tokens_compressed ?? '?'} tokens)`,
      data.match_type === 'exact' ? 'Exact match found, skipping embedding' : 'Searching semantic cache…',
      data.source === 'cache' ? 'Match found — returning cached response' : 'No match — calling Gemini API…',
    ]

    for (let i = 0; i < steps.length; i++) {
      setPending({ phase: 'reveal', data, steps, activeStep: i })
      await sleep(350)
    }
    await sleep(200)
    setPending(null)

    appendAssistantMessage({
      role: 'assistant',
      text: data.response,
      meta: {
        source: data.source,
        latency_ms: data.latency_ms,
        tokens_original: data.tokens_original,
        tokens_compressed: data.tokens_compressed,
        tokens_compressed: data.tokens_compressed,
        match_type: data.match_type,
                model: data.model,
      },
    })
  }

  const handleSend = (e) => {
    e.preventDefault()
    const text = input.trim()
    if (!text || isSending) return
    setInput('')
    runExchange(text)
  }

  const handleCopy = (text) => {
    navigator.clipboard.writeText(text)
    toast('Copied to clipboard')
  }

  const handleDelete = (id) => {
    deleteConversation(id)
    toast('Conversation deleted')
  }

  const handleMessagesClick = (e) => {
    if (e.target.classList.contains('md-copy')) {
      const pre = document.getElementById(e.target.dataset.target)
      if (pre) {
        navigator.clipboard.writeText(pre.textContent)
        e.target.textContent = 'Copied'
        toast('Code copied')
        setTimeout(() => (e.target.textContent = 'Copy'), 1200)
      }
    }
  }

  return (
    <div className="h-screen flex flex-col overflow-hidden">
      <Toasts />
      {settingsOpen && <SettingsModal onClose={() => setSettingsOpen(false)} />}

      <div className="flex flex-1 overflow-hidden">
        {sidebarOpen && (
          <div onClick={() => setSidebarOpen(false)} className="fixed inset-0 bg-black/50 z-20 md:hidden" />
        )}

        <aside
          className={`fixed md:static inset-y-0 left-0 z-30 w-[268px] flex-shrink-0 bg-sidebar border-r border-border flex flex-col transform transition-transform duration-200 ${
            sidebarOpen ? 'translate-x-0' : '-translate-x-full'
          } md:translate-x-0`}
        >
          <div className="p-4 flex items-center justify-between">
            <div className="text-lg font-bold">
              OM<span className="text-gold">R</span>IX
            </div>
            <button onClick={() => setSettingsOpen(true)} className="text-muted hover:text-text">
              <Settings size={16} />
            </button>
          </div>

          <button
            onClick={() => {
              createConversation()
              setSidebarOpen(false)
            }}
            className="mx-3 mt-2 mb-2 px-3 py-2 rounded-lg border border-border text-sm font-semibold hover:bg-text/5 text-left flex items-center gap-2"
          >
            <Plus size={16} className="text-gold" /> New chat
          </button>

          <div className="mx-3 mb-2 relative">
            <Search size={14} className="absolute left-2.5 top-1/2 -translate-y-1/2 text-muted" />
            <input
              ref={searchRef}
              value={search}
              onChange={(e) => setSearch(e.target.value)}
              placeholder="Search… (Ctrl+K)"
              className="w-full pl-8 pr-2 py-1.5 bg-bg border border-border rounded-lg text-[13px] outline-none focus:border-gold/40"
            />
          </div>

          <div className="flex-1 overflow-y-auto px-2 max-h-[32vh]">
            {order.map((g) =>
              groups[g] ? (
                <div key={g}>
                  <div className="text-[10.5px] font-mono uppercase tracking-wide text-muted px-2 pt-2 pb-1">{g}</div>
                  {groups[g].map((c) => (
                    <div
                      key={c.id}
                      onClick={() => {
                        selectConversation(c.id)
                        setSidebarOpen(false)
                      }}
                      className={`group px-3 py-2 rounded-lg text-[13.5px] cursor-pointer flex justify-between items-center gap-2 ${
                        c.id === activeId ? 'bg-gold/10 text-text' : 'text-muted hover:bg-text/5 hover:text-text'
                      }`}
                    >
                      <span className="truncate flex-1">{c.title || 'New chat'}</span>
                      <span
                        onClick={(e) => {
                          e.stopPropagation()
                          handleDelete(c.id)
                        }}
                        className="opacity-0 group-hover:opacity-100 text-muted hover:text-red-400"
                      >
                        <X size={13} />
                      </span>
                    </div>
                  ))}
                </div>
              ) : null
            )}
          </div>

          <div className="flex-1 md:hidden" />
          <RequestLogs />
          <LatencyChart />
          <UsageWidget />
                    <div className="mx-3 mb-3 text-center text-[13px] font-mono font-semibold text-gold">
            Redis · Spring Boot · FastAPI · Gemini
          </div>
        </aside>

        <main className="flex-1 flex flex-col min-w-0">
          <header className="px-4 md:px-6 py-4 border-b border-border flex items-center justify-between gap-3">
            <button onClick={() => setSidebarOpen(true)} className="md:hidden p-1.5 border border-border rounded-lg">
              <Menu size={18} />
            </button>
            <div className="text-sm text-muted font-mono truncate">Omrix / {active?.title || 'New chat'}</div>
            <div className="text-xs text-muted font-mono flex items-center gap-2 flex-shrink-0">
              <span className="w-2 h-2 rounded-full bg-gold animate-pulse" />
              LIVE
            </div>
          </header>

          <div
            className="flex-1 overflow-y-auto p-4 md:p-6 flex flex-col gap-4 max-w-[760px] w-full mx-auto"
            onClick={handleMessagesClick}
          >
            {!active || active.messages.length === 0 ? (
              <div className="m-auto text-center max-w-[520px] w-full px-4">
                <div className="text-2xl font-semibold mb-2">{greeting()}</div>
                <div className="text-muted text-sm mb-6">Ask anything — repeat questions come back instantly from cache.</div>
                <div className="grid grid-cols-1 sm:grid-cols-2 gap-2.5">
                  {SUGGESTIONS.map((s) => (
                    <button
                      key={s}
                      onClick={() => runExchange(s)}
                      className="text-left px-3.5 py-3 bg-surface border border-border rounded-xl text-[13px] hover:border-gold/35"
                    >
                      {s}
                    </button>
                  ))}
                </div>
              </div>
            ) : (
              active.messages.map((m, i) =>
                m.role === 'user' ? (
                  <div key={i} className="flex justify-end">
                    <div className="max-w-[78%] bg-bubble-user border border-violet/25 rounded-2xl rounded-br-md px-4 py-3 text-[15px]">
                      {m.text}
                    </div>
                  </div>
                ) : (
                  <div key={i} className="flex flex-col items-start">
                    <div
                      className="max-w-[78%] bg-surface border border-border rounded-2xl rounded-bl-md px-4 py-3 text-[15px] prose-chat"
                      dangerouslySetInnerHTML={{ __html: renderMarkdown(m.text) }}
                    />
                    {m.meta && (
                      <div className="mt-1 text-[11px] font-mono text-muted flex items-center gap-2">
                        <span
                          className={`px-2 py-0.5 rounded-full font-semibold ${
                            m.meta.source === 'cache'
                              ? 'bg-gold/10 text-gold border border-gold/30'
                              : 'bg-violet/10 text-violet border border-violet/30'
                          }`}
                        >
                         {m.meta.source === 'cache' ? `⚡ Redis cache hit${m.meta.match_type ? ' · ' + m.meta.match_type : ''}` : `🔮 ${modelLabel(m.meta.model)}`}
                        </span>
                        <span>{m.meta.latency_ms}ms</span>
                        <button onClick={() => handleCopy(m.text)} className="hover:text-text">
                          Copy
                        </button>
                        <button onClick={() => runExchange(active.messages[i - 1]?.text)} className="hover:text-text">
                          Regenerate
                        </button>
                      </div>
                    )}
                  </div>
                )
              )
            )}
            <ThinkingBox pending={pending} />
          </div>

          <form onSubmit={handleSend} className="border-t border-border p-3 md:p-4">
                      <div className="mb-2 flex items-center gap-2 text-xs text-muted">
            <span>Model:</span>
            <select
              value={model}
              onChange={(e) => setModel(e.target.value)}
              className="rounded-md border border-border bg-surface px-2 py-1 text-text outline-none"
            >
                           {MODEL_OPTIONS.map((m) => (
                <option key={m.value} value={m.value}>{m.label}</option>
              ))}
            </select>
          </div>
            <div className="max-w-[760px] mx-auto flex gap-2 bg-surface border border-border rounded-2xl px-4 py-2">
              <input
                value={input}
                onChange={(e) => setInput(e.target.value)}
                className="flex-1 bg-transparent outline-none text-sm py-2"
                placeholder="Message Omrix..."
              />
              <button disabled={isSending} className="bg-gold text-[#1f1e1d] font-bold text-sm px-4 rounded-lg disabled:opacity-40">
                Send
              </button>
            </div>
            <div className="text-center text-[11px] text-muted font-mono pt-2">
              Omrix can make mistakes. Verify important information.
            </div>
          </form>
        </main>
      </div>

      <TerminalPanel />
    </div>
  )
}