import { useInfiniteQuery } from '@tanstack/react-query'
import { useEffect, useRef } from 'react'
import { useTranslation } from 'react-i18next'
import { api } from '../../shared/api/client.ts'
import { useErrorText } from '../../shared/api/useErrorText.ts'
import { formatTime } from '../../shared/formatTime.ts'
import { linkButtonClass } from '../../shared/ui/button.ts'
import { Page } from '../../shared/ui/Page.tsx'
import { ForMembers } from '../accounts/ForMembers.tsx'

/** Everything that happened, newest first (docs/specs/00-foundation.md, section 8). */
export function NotificationsPage() {
  const { t } = useTranslation('notifications')
  return <ForMembers>{() => <Page title={t('title')}><NotificationList /></Page>}</ForMembers>
}

function NotificationList() {
  const { t } = useTranslation('notifications')
  const errorText = useErrorText()
  const notifications = useInfiniteQuery({
    queryKey: ['notifications'],
    queryFn: async ({ pageParam }) =>
      (await api.GET('/api/v1/notifications', { params: { query: { cursor: pageParam } } })).data!,
    initialPageParam: undefined as string | undefined,
    getNextPageParam: (page) => page.nextCursor ?? undefined,
  })
  const items = notifications.data?.pages.flatMap((page) => page.items)
  const list = useFocusOnFirstNewItem(notifications.data?.pages.map((page) => page.items.length) ?? [])
  return (
    <>
      {items?.length === 0 && <p>{t('none')}</p>}
      {!!items?.length && (
        <ul ref={list} className="w-full max-w-md divide-y divide-line border-y border-line">
          {items.map(({ id, template, values, createdAt }) => (
            <li key={id} tabIndex={-1} className="py-3 outline-none">
              <p className="text-ink">{t(`${template}.text`, { replace: values })}</p>
              <p className="text-base">{formatTime(createdAt)}</p>
            </li>
          ))}
        </ul>
      )}
      <div role="alert">
        {notifications.error && <p className="font-semibold text-error">{errorText(notifications.error)}</p>}
      </div>
      {notifications.hasNextPage && (
        <button
          type="button"
          aria-disabled={notifications.isFetchingNextPage}
          className={linkButtonClass}
          onClick={() => {
            if (!notifications.isFetchingNextPage) {
              void notifications.fetchNextPage()
            }
          }}
        >
          {t('showMore')}
        </button>
      )}
    </>
  )
}

/** After "Show more" the button moves down or goes away, so the keyboard and screen readers go on at the new items. */
function useFocusOnFirstNewItem(pageSizes: number[]) {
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
