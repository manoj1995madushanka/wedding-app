import { useMutation } from '@tanstack/react-query'
import { useTranslation } from 'react-i18next'
import { api } from '../../shared/api/client.ts'
import { useErrorText } from '../../shared/api/useErrorText.ts'
import { formatTime } from '../../shared/formatTime.ts'
import { buttonClass } from '../../shared/ui/button.ts'
import { focusOnContent } from '../../shared/ui/focusOnContent.ts'
import { Page } from '../../shared/ui/Page.tsx'
import { DataDownload } from './DataDownload.tsx'
import { Section } from './Section.tsx'
import { useUpdateMe } from './useMe.ts'

/** Takes the place of the person's own pages while the deletion of the account can still be undone (ACC-11). */
export function LeavingPage({ deletionAt }: { deletionAt: string }) {
  const { t } = useTranslation('accounts')
  const errorText = useErrorText()
  const updateMe = useUpdateMe()
  const keep = useMutation({
    mutationFn: async () => (await api.DELETE('/api/v1/me/deletion')).data!,
    onSuccess: (me) => {
      updateMe(me)
      focusOnContent()
    },
  })
  return (
    <Page title={t('leaving.title')}>
      <p>{t('leaving.text', { time: formatTime(deletionAt) })}</p>
      <button
        type="button"
        aria-disabled={keep.isPending}
        className={buttonClass}
        onClick={() => {
          if (!keep.isPending) {
            keep.mutate()
          }
        }}
      >
        {t('leaving.keep')}
      </button>
      <div role="alert">{keep.error && <p className="font-semibold text-error">{errorText(keep.error)}</p>}</div>
      <Section title={t('data.title')}>
        <DataDownload />
      </Section>
    </Page>
  )
}
