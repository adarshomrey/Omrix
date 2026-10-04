import { useEffect, useState } from 'react'
import { X, Sun, Moon, Monitor } from 'lucide-react'
import { useSettingsStore } from '../store/useSettingsStore'

export default function SettingsModal({ onClose }) {
  const { theme, setTheme } = useSettingsStore()
  const [tab, setTab] = useState('appearance')

  useEffect(() => {
    const onKey = (e) => {
      if (e.key === 'Escape') onClose()
    }
    window.addEventListener('keydown', onKey)
    return () => window.removeEventListener('keydown', onKey)
  }, [onClose])

  const tabs = [
    { id: 'general', label: 'General' },
    { id: 'appearance', label: 'Appearance' },
    { id: 'personalization', label: 'Personalization' },
    { id: 'data', label: 'Data controls' },
  ]

  return (
    <div className="fixed inset-0 bg-black/60 z-40 flex items-center justify-center p-4" onClick={onClose}>
      <div
        onClick={(e) => e.stopPropagation()}
        className="w-full max-w-[560px] bg-surface border border-border rounded-2xl overflow-hidden"
      >
        <div className="flex items-center justify-between px-5 py-4 border-b border-border">
          <div className="font-semibold">Settings</div>
          <button onClick={onClose} className="text-muted hover:text-text">
            <X size={18} />
          </button>
        </div>

        <div className="flex">
          <div className="w-[160px] border-r border-border py-3">
            {tabs.map((t) => (
              <button
                key={t.id}
                onClick={() => setTab(t.id)}
                className={`w-full text-left px-4 py-2 text-[13px] ${
                  tab === t.id ? 'text-text bg-bg/60 border-r-2 border-gold' : 'text-muted hover:text-text'
                }`}
              >
                {t.label}
              </button>
            ))}
          </div>

          <div className="flex-1 p-5 min-h-[220px]">
            {tab === 'general' && (
              <div className="text-sm text-muted">
                Omrix — prompt compression &amp; semantic caching gateway.
                <div className="mt-3 text-xs font-mono">Version: demo-build</div>
              </div>
            )}

            {tab === 'appearance' && (
              <div>
                <div className="text-[13px] font-semibold mb-3">Theme</div>
                <div className="grid grid-cols-3 gap-2">
                  {[
                    { id: 'light', label: 'Light', Icon: Sun },
                    { id: 'dark', label: 'Dark', Icon: Moon },
                    { id: 'system', label: 'System', Icon: Monitor },
                  ].map(({ id, label, Icon }) => (
                    <button
                      key={id}
                      onClick={() => setTheme(id)}
                      className={`flex flex-col items-center gap-1.5 py-3 rounded-xl border text-[12.5px] ${
                        theme === id ? 'border-gold text-text bg-gold/5' : 'border-border text-muted hover:text-text'
                      }`}
                    >
                      <Icon size={16} />
                      {label}
                    </button>
                  ))}
                </div>
              </div>
            )}

            {tab === 'personalization' && (
              <div className="text-sm text-muted">Personalization options coming soon.</div>
            )}

            {tab === 'data' && (
              <div className="text-sm text-muted">
                Conversation history is stored only in this browser (localStorage). Clearing browser data removes it.
              </div>
            )}
          </div>
        </div>
      </div>
    </div>
  )
}