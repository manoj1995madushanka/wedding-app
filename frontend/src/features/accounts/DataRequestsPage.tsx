import { useInfiniteQuery, useMutation } from '@tanstack/react-query'
import { useEffect, useRef, useState } from 'react'
import { useTranslation } from 'react-i18next'
import { api } from '../../shared/api/client.ts'
import { fieldErrors } from '../../shared/api/fieldErrors.ts'
import type { components } from '../../shared/api/schema.d.ts'
import { useErrorText } from '../../shared/api/useErrorText.ts'
import { formatTime } from '../../shared/formatTime.ts'
import { linkButtonClass } from '../../shared/ui/button.ts'
import { focusOnContent } from '../../shared/ui/focusOnContent.ts'
import { Form } from '../../shared/ui/Form.tsx'
import { Page } from '../../shared/ui/Page.tsx'
import { TextField } from '../../shared/ui/TextField.tsx'
import { useFocusOnFirstNewItem } from '../../shared/ui/useFocusOnFirstNewItem.ts'
import { ForMembers } from './ForMembers.tsx'
import { useFocusOnNewStep } from './PhoneSteps.tsx'
import { needsSecondFactor, SecondFactorForm } from './SecondFactorForm.tsx'

type DataRequest = components['schemas']['OpenDataRequest']
type Holder = components['schemas']['AccountHolder']

/** What people asked for and still wait for. Only for administrators (ACC-19). The server refuses everybody else. */
export function DataRequestsPage() {
  return <ForMembers>{() => <DataRequests />}</ForMembers>
}

function DataRequests() {
  const { t } = useTranslation('accounts')
  const requests = useInfiniteQuery({
    queryKey: ['dataRequests'],
    queryFn: async ({ pageParam }) =>
      (await api.GET('/api/v1/admin/data-requests', { params: { query: { cursor: pageParam } } })).data!,
    initialPageParam: undefined as string | undefined,
    getNextPageParam: (page) => page.nextCursor ?? undefined,
    // The server logs each call, so only the administrator decides when to make one.
    refetchOnWindowFocus: false,
    refetchOnReconnect: false,
  })
  const errorText = useErrorText()
  const items = requests.data?.pages.flatMap((page) => page.items)
  const list = useFocusOnFirstNewItem(requests.data?.pages.map((page) => page.items.length) ?? [])
  if (needsSecondFactor(requests.error)) {
    return (
      <Page title={t('secondFactor.title')}>
        <SecondFactorForm
          onConfirmed={async () => {
            await requests.refetch()
            focusOnContent()
          }}
        />
      </Page>
    )
  }
  return (
    <Page title={t('dataRequests.title')}>
      {items && (
        <>
          <p>{t('dataRequests.text')}</p>
          <p className="text-base">{t('dataRequests.logged')}</p>
        </>
      )}
      {items?.length === 0 && <p>{t('dataRequests.none')}</p>}
      {!!items?.length && (
        <ul ref={list} className="w-full divide-y divide-line border-y border-line">
          {items.map((request) => (
            <li key={`${request.kind} ${request.account}`} tabIndex={-1} className="py-4 outline-none">
              <RequestDetails request={request} />
              <AccountHolder request={request} onLocked={() => void requests.refetch()} />
            </li>
          ))}
        </ul>
      )}
      <div role="alert">
        {requests.error && <p className="font-semibold text-error">{errorText(requests.error)}</p>}
      </div>
      {requests.hasNextPage && (
        <button
          type="button"
          aria-disabled={requests.isFetchingNextPage}
          className={linkButtonClass}
          onClick={() => {
            if (!requests.isFetchingNextPage) {
              void requests.fetchNextPage()
            }
          }}
        >
          {t('dataRequests.showMore')}
        </button>
      )}
    </Page>
  )
}

function RequestDetails({ request }: { request: DataRequest }) {
  const { t } = useTranslation('accounts')
  const due = formatTime(request.dueAt)
  return (
    <>
      <p className="font-semibold text-ink">{t(`dataRequests.${request.kind}`)}</p>
      {request.late ? (
        <p className="text-base font-semibold text-error">{t('dataRequests.late', { time: due })}</p>
      ) : (
        <p className="text-base">{t('dataRequests.due', { time: due })}</p>
      )}
      <p className="text-base">{t('dataRequests.requested', { time: formatTime(request.requestedAt) })}</p>
      <p className="text-base wrap-anywhere">{t('dataRequests.account', { id: request.account })}</p>
    </>
  )
}

/** Shows the name and phone number after a reason was typed (ACC-20). They are gone when the page is closed. */
function AccountHolder({ request, onLocked }: { request: DataRequest; onLocked: () => void }) {
  const { t } = useTranslation('accounts')
  const [asking, setAsking] = useState(false)
  const show = useMutation({
    mutationFn: async (reason: string) =>
      (
        await api.POST('/api/v1/admin/data-requests/{account}/holder', {
          params: { path: { account: request.account } },
          body: { reason },
        })
      ).data!,
    onError: (error) => {
      if (needsSecondFactor(error)) {
        onLocked() // the twelve hours ended meanwhile, so the list is refused too
      }
    },
  })
  const content = useFocusOnNewStep(asking ? 'reason' : 'start')
  const errorOf = fieldErrors(show.error, { reason: t('dataRequests.reasonInvalid') })
  return (
    <div ref={content} className="mt-2">
      {show.data ? (
        <HolderDetails holder={show.data} />
      ) : asking ? (
        <Form
          submit={t('dataRequests.confirm')}
          pending={show.isPending}
          error={show.error}
          onSubmit={(fields) => show.mutate(String(fields.get('reason')))}
        >
          <TextField
            label={t('dataRequests.reason')}
            hint={t('dataRequests.reasonHint')}
            error={errorOf('reason')}
            name="reason"
            autoComplete="off"
          />
        </Form>
      ) : (
        <button
          type="button"
          aria-label={t('dataRequests.showNamed', { kind: t(`dataRequests.${request.kind}`), id: request.account })}
          className={linkButtonClass}
          onClick={() => setAsking(true)}
        >
          {t('dataRequests.show')}
        </button>
      )}
    </div>
  )
}

/** Takes the place of the form, so the keyboard and screen readers go on here. */
function HolderDetails({ holder }: { holder: Holder }) {
  const details = useRef<HTMLDivElement>(null)
  useEffect(() => details.current?.focus(), [])
  return (
    <div ref={details} tabIndex={-1} className="text-ink outline-none">
      <p className="font-semibold wrap-anywhere">{holder.displayName}</p>
      <a href={`tel:${holder.phone}`} className={linkButtonClass}>
        {holder.phone}
      </a>
    </div>
  )
}
