import { useEffect, useRef, useState } from 'react'
import { useTerminalStore } from '../store/useTerminalStore'
import { ChevronDown, ChevronUp } from 'lucide-react'

export default function TerminalPanel() {
  const lines = useTerminalStore((s) => s.lines)
  const [open, setOpen] = useState(true)
  const boxRef = useRef(null)

  useEffect(() => {
    if (boxRef.current) boxRef.current.scrollTop = boxRef.current.scrollHeight
  }, [lines, open])

  return (
       <div className="border-t border-border bg-black flex-shrink-0">
      <div className="flex items-center gap-2 px-4 py-1.5 text-[11px] text-muted font-mono bg-black">
        <span className="flex gap-1.5">
          <i className="w-2.5 h-2.5 rounded-full bg-[#ff5f57] inline-block" />
          <i className="w-2.5 h-2.5 rounded-full bg-[#febc2e] inline-block" />
          <i className="w-2.5 h-2.5 rounded-full bg-[#28c840] inline-block" />
        </span>
        <span>omrix — gateway.log</span>
        <button onClick={() => setOpen(!open)} className="ml-auto flex items-center gap-1 hover:text-text">
          {open ? <ChevronDown size={13} /> : <ChevronUp size={13} />}
          {open ? 'Hide' : 'Show'}
        </button>
      </div>
      {open && (
                <div ref={boxRef} className="h-[200px] overflow-y-auto px-4 pb-3 font-mono text-[12px] leading-[1.7] bg-black">
          {lines.length === 0 && <div className="text-muted">Waiting for requests…</div>}
          {lines.map((l) => (
            <div key={l.id} className={l.kind === 'ok' ? 'text-gold' : l.kind === 'miss' ? 'text-violet' : 'text-muted'}>
              {l.text}
            </div>
          ))}
        </div>
      )}
    </div>
  )
}