import { useEffect, useRef } from 'react'

/** After "Show more" the button moves down or goes away, so the keyboard and screen readers go on at the new items. */
export function useFocusOnFirstNewItem(pageSizes: number[]) {
  const list = useRef<HTMLUListElement>(null)
  const shownPages = useRef(0)
  const pages = pageSizes.length
  const before = pageSizes.slice(0, -1).reduce((sum, size) => sum + size, 0)
  useEffect(() => {
    if (shownPages.current > 0 && pages > shownPages.current) {
      list.current?.querySelectorAll('li')[before]?.focus()
    }
    shownPages.current = pages
  }, [pages, before])
  return list
}
