import { useMutation } from '@tanstack/react-query'
import type { ReactNode } from 'react'
import { useTranslation } from 'react-i18next'
import { Link } from 'react-router'
import { api } from '../../shared/api/client.ts'
import { useErrorText } from '../../shared/api/useErrorText.ts'
import { linkButtonClass } from '../../shared/ui/button.ts'
import { Page } from '../../shared/ui/Page.tsx'
import { EmailSwitches } from '../notification/EmailSwitches.tsx'
import { ConsentSettings } from './ConsentSettings.tsx'
import { EmailSettings } from './EmailSettings.tsx'
import { ForMembers } from './ForMembers.tsx'
import { LanguageChoice } from './LanguageChoice.tsx'
import { TermsLink } from './TermsLink.tsx'
import { type Me, useUpdateMe } from './useMe.ts'

/** Language, email address, emails, consents and devices (docs/specs/01-accounts.md, screen 5). */
export function SettingsPage() {
  const { t } = useTranslation('accounts')
  return (
    <ForMembers>
      {(me) => (
        <Page title={t('settings.title')}>
          <Section title={t('settings.language')}>
            <LanguageSettings me={me} />
          </Section>
          <Section title={t('settings.email')}>
            <EmailSettings me={me} />
          </Section>
          {me.email && (
            <Section title={t('settings.emails')}>
              <EmailSwitches />
            </Section>
          )}
          <Section title={t('settings.consents')}>
            <ConsentSettings />
            <TermsLink />
          </Section>
          <Section title={t('devices.title')}>
            <Link to="/devices" className={linkButtonClass}>
              {t('settings.devices')}
            </Link>
          </Section>
        </Page>
      )}
    </ForMembers>
  )
}

function Section({ title, children }: { title: string; children: ReactNode }) {
  return (
    <section className="flex w-full flex-col items-start gap-3 border-t border-line pt-6">
      <h2 className="text-xl font-semibold text-ink">{title}</h2>
      {children}
    </section>
  )
}

function LanguageSettings({ me }: { me: Me }) {
  const { t } = useTranslation('accounts')
  const errorText = useErrorText()
  const updateMe = useUpdateMe()
  const change = useMutation({
    mutationFn: async (language: string) => (await api.PATCH('/api/v1/me', { body: { language } })).data!,
    onSuccess: updateMe,
  })
  const chosen = change.isPending ? change.variables : me.language
  return (
    <>
      <LanguageChoice
        input={(language) => ({
          checked: language === chosen,
          onChange: () => {
            if (!change.isPending) {
              change.mutate(language)
            }
          },
        })}
      />
      <p className="text-base">{t('settings.websiteLanguage')}</p>
      <div role="alert">{change.error && <p className="font-semibold text-error">{errorText(change.error)}</p>}</div>
    </>
  )
}
