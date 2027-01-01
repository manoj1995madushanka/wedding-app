import type { ReactNode } from 'react'
import { Navigate } from 'react-router'
import { useErrorText } from '../../shared/api/useErrorText.ts'
import { LeavingPage } from './LeavingPage.tsx'
import { type Me, useMe } from './useMe.ts'

/**
 * Shows the content to a person who is logged in, and sends a visitor to the login. Somebody who deletes their account
 * sees only how to keep it.
 */
export function ForMembers({ children }: { children: (me: Me) => ReactNode }) {
  const errorText = useErrorText()
  const { data: me, error } = useMe()
  if (me === null) {
    return <Navigate to="/log-in" replace />
  }
  if (me) {
    return me.deletionAt ? <LeavingPage deletionAt={me.deletionAt} /> : children(me)
  }
  return error && <p role="alert" className="font-semibold text-error">{errorText(error)}</p>
}
