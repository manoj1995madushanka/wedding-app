import type { RouteObject } from 'react-router'
import { ErrorPage } from './ErrorPage.tsx'
import { HomePage } from './HomePage.tsx'
import { Layout } from './Layout.tsx'
import { NotFoundPage } from './NotFoundPage.tsx'

export const routes: RouteObject[] = [
  {
    Component: Layout,
    HydrateFallback: () => null, // for the moment in which the first page is downloaded
    children: [
      {
        ErrorBoundary: ErrorPage,
        // Features add their pages here with `lazy`, so a visitor downloads only the pages they open.
        children: [
          { index: true, Component: HomePage },
          { path: 'sign-up', lazy: async () => ({ Component: (await import('../features/accounts/SignUpPage.tsx')).SignUpPage }) },
          { path: 'log-in', lazy: async () => ({ Component: (await import('../features/accounts/LogInPage.tsx')).LogInPage }) },
          {
            path: 'forgot-password',
            lazy: async () => ({ Component: (await import('../features/accounts/ForgotPasswordPage.tsx')).ForgotPasswordPage }),
          },
          { path: 'devices', lazy: async () => ({ Component: (await import('../features/accounts/DevicesPage.tsx')).DevicesPage }) },
          { path: 'settings', lazy: async () => ({ Component: (await import('../features/accounts/SettingsPage.tsx')).SettingsPage }) },
          {
            path: 'admin/data-requests',
            lazy: async () => ({ Component: (await import('../features/accounts/DataRequestsPage.tsx')).DataRequestsPage }),
          },
          { path: 'terms', lazy: async () => ({ Component: (await import('../features/accounts/TermsPage.tsx')).TermsPage }) },
          {
            path: 'notifications',
            lazy: async () => ({ Component: (await import('../features/notification/NotificationsPage.tsx')).NotificationsPage }),
          },
          { path: '*', Component: NotFoundPage },
        ],
      },
    ],
  },
]
