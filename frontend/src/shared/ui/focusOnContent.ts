/** Call this when the whole page changes at the same address. The keyboard and screen readers go on at its start. */
export function focusOnContent() {
  document.getElementById('content')?.focus()
}
