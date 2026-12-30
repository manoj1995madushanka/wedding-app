import type accounts from './en/accounts.json'
import type common from './en/common.json'
import type districts from './en/districts.json'
import type errors from './en/errors.json'

// Makes t('a key that does not exist') a type error. Add each new file of texts here.
declare module 'i18next' {
  interface CustomTypeOptions {
    defaultNS: 'common'
    resources: {
      accounts: typeof accounts
      common: typeof common
      districts: typeof districts
      errors: typeof errors
    }
  }
}
