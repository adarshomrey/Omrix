export const MODEL_OPTIONS = [
  { value: 'gemini', label: 'Gemini' },
  { value: 'or-apodex', label: 'Apodex (OpenRouter)' },
  { value: 'or-nemotron', label: 'Nemotron (OpenRouter)' },
]

export const DEFAULT_MODEL = 'gemini'

export function isValidModel(value) {
  return MODEL_OPTIONS.some((m) => m.value === value)
}

export function modelLabel(value) {
  const found = MODEL_OPTIONS.find((m) => m.value === value)
  return found ? found.label.split(' ')[0].toLowerCase() : 'gemini'
}