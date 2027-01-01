import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { useRef } from 'react'
import { useTranslation } from 'react-i18next'
import { Navigate } from 'react-router'
import { api } from '../../shared/api/client.ts'
import type { components } from '../../shared/api/schema.d.ts'
import { useErrorText } from '../../shared/api/useErrorText.ts'
import { linkButtonClass } from '../../shared/ui/button.ts'
import { Page } from '../../shared/ui/Page.tsx'
import { useMe } from './useMe.ts'

type Device = components['schemas']['MyDevice']

const KEY = ['devices']

/** Swedish writes 2026-12-30 10:00, which everybody can read. Chrome has no month names in Sinhala. */
const timeFormat = new Intl.DateTimeFormat('sv-SE', { dateStyle: 'short', timeStyle: 'short', timeZone: 'Asia/Colombo' })

/** Where the person is logged in, and a button to end each login (ACC-7). */
export function DevicesPage() {
  const { t } = useTranslation('accounts')
  const { data: me } = useMe()
  if (me === null) {
    return <Navigate to="/log-in" replace />
  }
  return (
    <Page title={t('devices.title')}>
      <p>{t('devices.text')}</p>
      {me && <DeviceList />}
    </Page>
  )
}

function DeviceList() {
  const { t } = useTranslation('accounts')
  const errorText = useErrorText()
  const queries = useQueryClient()
  const status = useRef<HTMLParagraphElement>(null)
  const devices = useQuery({
    queryKey: KEY,
    queryFn: async () => (await api.GET('/api/v1/me/devices')).data!,
  })
  const end = useMutation({
    mutationFn: (device: Device) => api.DELETE('/api/v1/me/devices/{id}', { params: { path: { id: device.id } } }),
    onSuccess: () => status.current?.focus(), // the button that was pressed goes away
    onSettled: () => queries.invalidateQueries({ queryKey: KEY }),
  })
  const error = end.error ?? devices.error
  return (
    <>
      <ul className="w-full max-w-md divide-y divide-line border-y border-line">
        {devices.data?.map((device) => (
          <DeviceItem key={device.id} device={device} pending={end.isPending} onEnd={() => end.mutate(device)} />
        ))}
      </ul>
      <p ref={status} role="status" tabIndex={-1} className="outline-none">
        {end.isSuccess && t('devices.ended')}
      </p>
      <div role="alert">{error && <p className="font-semibold text-error">{errorText(error)}</p>}</div>
    </>
  )
}

function DeviceItem({ device, pending, onEnd }: { device: Device; pending: boolean; onEnd: () => void }) {
  const { t } = useTranslation('accounts')
  const name = [device.browser, device.system].filter(Boolean).join(', ') || t('devices.unknown')
  const time = timeFormat.format(new Date(device.loggedInAt))
  return (
    <li className="py-3">
      <p className="font-semibold text-ink">{name}</p>
      <p className="text-base">{t('devices.since', { time })}</p>
      {device.current ? (
        <p className="text-base font-semibold text-ink">{t('devices.current')}</p>
      ) : (
        <button
          type="button"
          aria-label={t('devices.endNamed', { name, time })}
          aria-disabled={pending}
          className={linkButtonClass}
          onClick={() => {
            if (!pending) {
              onEnd()
            }
          }}
        >
          {t('devices.end')}
        </button>
      )}
    </li>
  )
}
