import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { useRef } from 'react'
import { useTranslation } from 'react-i18next'
import { api } from '../../shared/api/client.ts'
import { useErrorText } from '../../shared/api/useErrorText.ts'
import { formatTime } from '../../shared/formatTime.ts'
import { buttonClass, linkButtonClass } from '../../shared/ui/button.ts'

const KEY = ['dataExport']
const CHECK_AGAIN = 5_000 // milliseconds

/** "Download my data" (ACC-10). The server needs a moment to prepare the ZIP, and keeps it for seven days. */
export function DataDownload() {
  const { t } = useTranslation('accounts')
  const errorText = useErrorText()
  const queries = useQueryClient()
  const status = useRef<HTMLParagraphElement>(null)
  const download = useQuery({
    queryKey: KEY,
    queryFn: async () => (await api.GET('/api/v1/me/data-export')).data!,
    refetchInterval: (query) => query.state.data?.state === 'PREPARING' && CHECK_AGAIN,
  })
  const ask = useMutation({
    mutationFn: async () => (await api.POST('/api/v1/me/data-export')).data!,
    onSuccess: (preparing) => {
      queries.setQueryData(KEY, preparing)
      status.current?.focus() // the button that was pressed goes away
    },
  })
  const state = download.data?.state
  const availableUntil = download.data?.availableUntil
  const error = ask.error ?? download.error
  return (
    <>
      <p>{t('data.text')}</p>
      <p ref={status} role="status" tabIndex={-1} className="outline-none">
        {state === 'PREPARING' && t('data.preparing')}
        {availableUntil && t('data.ready', { time: formatTime(availableUntil) })}
      </p>
      {state === 'READY' && (
        <a href="/api/v1/me/data-export/file" download className={buttonClass}>
          {t('data.download')}
        </a>
      )}
      {(state === 'NONE' || state === 'READY') && (
        <button
          type="button"
          aria-disabled={ask.isPending}
          className={linkButtonClass}
          onClick={() => {
            if (!ask.isPending) {
              ask.mutate()
            }
          }}
        >
          {t(state === 'READY' ? 'data.prepareAgain' : 'data.prepare')}
        </button>
      )}
      <div role="alert">{error && <p className="font-semibold text-error">{errorText(error)}</p>}</div>
    </>
  )
}
