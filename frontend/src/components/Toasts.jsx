import { useToastStore } from '../store/useToastStore'

export default function Toasts() {
  const toasts = useToastStore((s) => s.toasts)

  return (
    <div className="fixed bottom-5 right-5 z-50 flex flex-col gap-2">
      {toasts.map((t) => (
        <div
          key={t.id}
          className={`px-4 py-2.5 rounded-lg text-[13px] font-mono border shadow-lg ${
            t.kind === 'error'
              ? 'bg-red-500/10 border-red-500/30 text-red-300'
              : 'bg-surface border-border text-text'
          }`}
        >
          {t.message}
        </div>
      ))}
    </div>
  )
}