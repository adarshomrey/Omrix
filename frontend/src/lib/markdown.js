function escapeHtml(s) {
  return s.replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;')
}

function inlineMd(s) {
  s = escapeHtml(s)
  s = s.replace(/`([^`]+)`/g, '<code>$1</code>')
  s = s.replace(/\*\*([^*]+)\*\*/g, '<strong>$1</strong>')
  s = s.replace(/\*([^*]+)\*/g, '<em>$1</em>')
  return s
}

export function renderMarkdown(md) {
  const codeBlocks = []
  let text = md.replace(/```(\w*)\n([\s\S]*?)```/g, (m, lang, code) => {
    codeBlocks.push({ lang: lang || 'text', code })
    return '\u0000CB' + (codeBlocks.length - 1) + '\u0000'
  })

  const lines = text.split('\n')
  let html = ''
  let listType = null

  function closeList() {
    if (listType) {
      html += `</${listType}>`
      listType = null
    }
  }

  for (const line of lines) {
    const cb = line.match(/^\u0000CB(\d+)\u0000$/)
    if (cb) {
      closeList()
      const block = codeBlocks[parseInt(cb[1], 10)]
      const codeId = 'cb_' + Math.random().toString(36).slice(2, 9)
      html += `<div class="md-code" data-lang="${escapeHtml(block.lang)}" data-code-id="${codeId}"><div class="md-code-head"><span>${escapeHtml(
        block.lang
      )}</span><button class="md-copy" data-target="${codeId}">Copy</button></div><pre id="${codeId}">${escapeHtml(
        block.code.trim()
      )}</pre></div>`
      continue
    }
    const h = line.match(/^(#{1,3})\s+(.*)/)
    if (h) {
      closeList()
      const level = h[1].length + 2
      html += `<h${level}>${inlineMd(h[2])}</h${level}>`
      continue
    }
    const ul = line.match(/^\s*[-*]\s+(.*)/)
    if (ul) {
      if (listType !== 'ul') {
        closeList()
        html += '<ul>'
        listType = 'ul'
      }
      html += `<li>${inlineMd(ul[1])}</li>`
      continue
    }
    const ol = line.match(/^\s*\d+\.\s+(.*)/)
    if (ol) {
      if (listType !== 'ol') {
        closeList()
        html += '<ol>'
        listType = 'ol'
      }
      html += `<li>${inlineMd(ol[1])}</li>`
      continue
    }
    closeList()
    if (line.trim() === '') continue
    html += `<p>${inlineMd(line)}</p>`
  }
  closeList()
  return html
}