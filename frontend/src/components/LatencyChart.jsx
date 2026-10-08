import { useLatencyStore } from '../store/useLatencyStore'

const CHART_H = 64

export default function LatencyChart() {
  const points = useLatencyStore((s) => s.points)
  const max = Math.max(1, ...points.map((p) => p.ms))

  return (
    <div className="mx-3 mb-3 p-4 bg-surface border border-border rounded-xl">
      <div className="text-[11px] font-mono uppercase tracking-wide text-muted mb-2">
        Latency (last {points.length || 0})
      </div>

      {points.length === 0 ? (
        <div className="text-xs text-muted">Send a message to see latency.</div>
      ) : (
        <div className="flex items-end gap-1" style={{ height: CHART_H + 16 }}>
          {points.map((p, i) => {
            const h = Math.max(3, Math.round((p.ms / max) * CHART_H))
            const isHit = p.source === 'cache'
            return (
              <div key={i} className="flex-1 flex flex-col items-center justify-end">
                <span className="text-[9px] font-mono text-muted mb-0.5">
                  {p.ms >= 1000 ? (p.ms / 1000).toFixed(1) + 's' : p.ms + 'ms'}
                </span>
                <div
                  title={(isHit ? 'cache hit' : 'LLM call') + ' · ' + p.ms + 'ms'}
                  style={{
                    height: h,
                    width: '100%',
                    borderRadius: 3,
                    background: isHit ? '#f5b73b' : '#8b7cf6',
                  }}
                />
              </div>
            )
          })}
        </div>
      )}

      <div className="flex gap-3 mt-2 text-[10px] text-muted">
        <span><span style={{ color: '#f5b73b' }}>■</span> cache hit</span>
        <span><span style={{ color: '#8b7cf6' }}>■</span> LLM call</span>
      </div>
    </div>
  )
}