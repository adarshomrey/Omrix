const API_BASE = import.meta.env.DEV ? 'http://localhost:8080' : ''

export async function callProxy(prompt, model = 'gemini') {
  const res = await fetch(`${API_BASE}/proxy`, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ prompt, model }),
  })
  const data = await res.json()
  return { ok: res.ok, data }
}

export async function fetchMetrics() {
  const res = await fetch(`${API_BASE}/metrics`)
  return res.json()
}