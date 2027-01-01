import { useMutation } from '@tanstack/react-query'
import { useTranslation } from 'react-i18next'
import { Link, useNavigate } from 'react-router'
import { api } from '../../shared/api/client.ts'
import { useErrorText } from '../../shared/api/useErrorText.ts'
import { linkButtonClass } from '../../shared/ui/button.ts'
import { useChangePerson, useMe } from './useMe.ts'

/** Sign-up and login for visitors, and the person's own pages and the logout for everybody else. */
export function AccountMenu() {
  const { t } = useTranslation('accounts')
  const { data: me, isPending } = useMe()
  if (isPending) {
    return null
  }
  return me ? (
    <nav className="flex flex-wrap gap-x-4">
      <Link to="/notifications" className={linkButtonClass}>
        {t('menu.notifications')}
      </Link>
      <Link to="/settings" className={linkButtonClass}>
        {t('menu.settings')}
      </Link>
      {me.roles.includes('ADMIN') && (
        <Link to="/admin/data-requests" className={linkButtonClass}>
          {t('menu.administration')}
        </Link>
      )}
      <LogOut />
    </nav>
  ) : (
    <nav className="flex flex-wrap gap-x-4">
      <Link to="/log-in" className={linkButtonClass}>
        {t('menu.logIn')}
      </Link>
      <Link to="/sign-up" className={linkButtonClass}>
        {t('menu.signUp')}
      </Link>
    </nav>
  )
}

function LogOut() {
  const { t } = useTranslation('accounts')
  const errorText = useErrorText()
  const changePerson = useChangePerson()
  const navigate = useNavigate()
  const logOut = useMutation({
    mutationFn: () => api.POST('/api/v1/auth/logout'),
    onSuccess: async () => {
      await navigate('/')
      changePerson(null)
    },
  })
  return (
    <div>
      <button type="button" aria-disabled={logOut.isPending} className={linkButtonClass} onClick={() => logOut.mutate()}>
        {t('menu.logOut')}
      </button>
      {logOut.error && (
        <p role="alert" className="text-base font-semibold text-error">
          {errorText(logOut.error)}
        </p>
      )}
    </div>
  )
}
