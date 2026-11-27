const announcer = document.createElement('div')
announcer.setAttribute('aria-live', 'polite')
announcer.classList.add('visually-hidden')
let announceTimer
let announcedField
const checked = new WeakSet()
const announced = new WeakSet()

function linkError(el, shown) {
  const errorId = el.dataset.error
  if (!errorId) return
  const ids = (el.getAttribute('aria-describedby') || '').split(/\s+/).filter((id) => id && id !== errorId)
  if (shown) ids.push(errorId)
  if (ids.length) el.setAttribute('aria-describedby', ids.join(' '))
  else el.removeAttribute('aria-describedby')
}

function spokenText(node) {
  const copy = node.cloneNode(true)
  copy.querySelectorAll('[aria-hidden="true"]').forEach((item) => item.remove())
  copy.querySelectorAll('[role="img"][aria-label]').forEach((item) => {
    item.replaceWith(`${item.getAttribute('aria-label')}：`)
  })
  return copy.textContent.replace(/\s+/g, ' ').trim()
}

function announceError(el) {
  const error = document.getElementById(el.dataset.error)
  if (!error) return
  const label = el.labels?.[0] ? `${spokenText(el.labels[0])}：` : ''
  clearTimeout(announceTimer)
  announcer.textContent = ''
  announcedField = el
  announceTimer = setTimeout(() => {
    announcer.textContent = label + spokenText(error)
  }, 500)
}

function syncAria(el, { validate = false, announce = false } = {}) {
  if (!el.matches?.('input, select, textarea')) return
  if (validate) checked.add(el)
  const invalid = el.willValidate && !el.validity.valid && (checked.has(el) || el.matches(':is(:user-invalid)'))
  el.setAttribute('aria-invalid', String(invalid))
  linkError(el, invalid)
  if (invalid) {
    if (announce && !announced.has(el)) {
      announceError(el)
      announced.add(el)
    }
  } else {
    announced.delete(el)
    if (announcedField === el) {
      clearTimeout(announceTimer)
      announcer.textContent = ''
    }
  }
}

function markMissing(root) {
  root.querySelectorAll('input, select, textarea').forEach((el) => {
    if (!el.hasAttribute('aria-invalid')) el.setAttribute('aria-invalid', 'false')
  })
}

export function installFormFeedback() {
  if (document.body.dataset.formFeedback) return
  document.body.dataset.formFeedback = 'true'
  document.body.append(announcer)
  markMissing(document)
  const interacted = new WeakSet()
  document.addEventListener('input', ({ target }) => {
    interacted.add(target)
    syncAria(target)
    // 确认密码的有效性也可能随密码框变化。
    const confirmation = target.id === 'password' && target.form?.elements.namedItem('confirm')
    if (confirmation) syncAria(confirmation)
  })
  document.addEventListener('blur', ({ target }) => {
    syncAria(target, { validate: interacted.has(target), announce: true })
  }, true)
  document.addEventListener('change', ({ target }) => {
    syncAria(target, { validate: true, announce: true })
    if (target.type === 'radio' && target.form) {
      for (const control of target.form.elements) {
        if (control.type === 'radio' && control.name === target.name) syncAria(control)
      }
    }
  })
  document.addEventListener('invalid', ({ target }) => {
    announced.add(target)
    syncAria(target, { validate: true })
  }, true)
  const observer = new MutationObserver(() => markMissing(document))
  observer.observe(document.body, { childList: true, subtree: true })
}
