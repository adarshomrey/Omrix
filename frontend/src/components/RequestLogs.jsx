import { useState } from 'react'
import { createPortal } from 'react-dom'
import { useRequestLogStore } from '../store/useRequestLogStore'

function kindOf(e) {
  if (e.source === 'cache') return e.match_type === 'exact' ? 'HIT exact' : 'HIT semantic'
  return 'MISS'
}

export default function RequestLogs() {
  const [open, setOpen] = useState(false)
  const entries = useRequestLogStore((s) => s.entries)
  const clear = useRequestLogStore((s) => s.clear)

  return (
    <>
      <button
        onClick={() => setOpen(true)}
        style={{ position: 'fixed', top: 12, right: 110, zIndex: 40 }}
        className="text-[11px] font-mono uppercase tracking-wide text-muted border border-border rounded-md px-2 py-1 hover:text-gold"
      >
        Logs ({entries.length})
      </button>

      {open && createPortal(
        <div
          onClick={() => setOpen(false)}
          style={{ position: 'fixed', inset: 0, zIndex: 50, background: 'rgba(0,0,0,0.6)' }}
          className="flex items-center justify-center"
        >
          <div
            onClick={(e) => e.stopPropagation()}
            style={{ width: 'min(1000px, 94vw)', maxHeight: '80vh' }}
            className="bg-surface border border-border rounded-xl p-4 flex flex-col"
          >
            <div className="flex items-center justify-between mb-3">
              <div className="text-xs font-mono uppercase tracking-wide text-muted">
                Request logs (latest first)
              </div>
              <div className="flex gap-3 text-xs">
                <button onClick={clear} className="text-muted hover:text-red-400">Clear</button>
                <button onClick={() => setOpen(false)} className="text-muted hover:text-gold">Close</button>
              </div>
            </div>

            <div style={{ overflow: 'auto' }}>
              {entries.length === 0 ? (
                <div className="text-xs text-muted p-4">No requests yet. Send a message.</div>
              ) : (
                <table className="w-full text-xs font-mono">
                  <thead>
                    <tr className="text-left text-muted">
                      <th className="py-1 pr-3">Time</th>
                      <th className="pr-3">Result</th>
                      <th className="pr-3">Model</th>
                      <th className="pr-3">Latency</th>
                      <th className="pr-3">Tokens</th>
                      <th>Prompt</th>
                    </tr>
                  </thead>
                  <tbody>
                    {entries.map((e) => {
                      const hit = e.source === 'cache'
                      return (
                        <tr key={e.id} className="border-t border-border">
                          <td className="py-1 pr-3 text-muted">{e.time.toLocaleTimeString()}</td>
                          <td className="pr-3" style={{ color: hit ? '#f5b73b' : '#8b7cf6' }}>{kindOf(e)}</td>
                          <td className="pr-3">{e.model || '-'}</td>
                          <td className="pr-3">{e.latency_ms}ms</td>
                          <td className="pr-3">{e.tokens_original}→{e.tokens_compressed}</td>
                          <td style={{ maxWidth: 320, overflow: 'hidden', textOverflow: 'ellipsis', whiteSpace: 'nowrap' }}>
                            {e.prompt}
                          </td>
                        </tr>
                      )
                    })}
                  </tbody>
                </table>
              )}
            </div>
          </div>
                </div>,
        document.body
      )}
    </>
  )
}