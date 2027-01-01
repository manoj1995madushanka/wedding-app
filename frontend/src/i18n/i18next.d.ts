import type accounts from './en/accounts.json'
import type common from './en/common.json'
import type consents from './en/consents.json'
import type districts from './en/districts.json'
import type errors from './en/errors.json'
import type notifications from './en/notifications.json'
import type terms from './en/terms.json'

// Makes t('a key that does not exist') a type error. Add each new file of texts here.
declare module 'i18next' {
  interface CustomTypeOptions {
    defaultNS: 'common'
    resources: {
      accounts: typeof accounts
      common: typeof common
      consents: typeof consents
      districts: typeof districts
      errors: typeof errors
      notifications: typeof notifications
      terms: typeof terms
    }
  }
}
