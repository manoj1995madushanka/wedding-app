import { render, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { createMemoryRouter, RouterProvider } from 'react-router'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import { changeLanguage, startI18n } from '../i18n/i18n.ts'
import { ApiError } from '../shared/api/ApiError.ts'
import { ErrorPage } from './ErrorPage.tsx'
import { Layout } from './Layout.tsx'
import { routes } from './routes.tsx'

function open(address: string, pages = routes) {
  render(<RouterProvider router={createMemoryRouter(pages, { initialEntries: [address] })} />)
}

beforeEach(async () => {
  vi.spyOn(window, 'scrollTo').mockImplementation(() => {}) // jsdom cannot scroll
  await startI18n()
  await changeLanguage('en')
})

describe('pages', () => {
  it('shows the home page', () => {
    open('/')

    expect(screen.getByRole('heading', { level: 1 })).toHaveTextContent('Everything for your wedding')
    expect(document.title).toBe('Everything for your wedding, in one place | Wedding App')
  })

  it('shows an unknown address as not found, with a way home', async () => {
    open('/nothing-here')
    expect(screen.getByRole('heading', { level: 1 })).toHaveTextContent('Page not found')

    await userEvent.click(screen.getByRole('link', { name: 'Go to the home page' }))

    expect(screen.getByRole('heading', { level: 1 })).toHaveTextContent('Everything for your wedding')
    expect(screen.getByRole('main')).toHaveFocus()
  })

  it.each([
    { error: new ApiError({ status: 403, code: 'FORBIDDEN' }), text: 'You do not have permission to do this.' },
    { error: new ApiError({ status: 418, code: 'I_AM_A_TEAPOT' }), text: 'This did not work. Try again in a few minutes.' },
    { error: new Error('secret detail'), text: 'This did not work. Try again in a few minutes.' },
  ])('explains "$error.message" and keeps the header', ({ error, text }) => {
    vi.spyOn(console, 'error').mockImplementation(() => {})
    const Broken = () => {
      throw error
    }
    open('/', [{ Component: Layout, children: [{ ErrorBoundary: ErrorPage, children: [{ index: true, Component: Broken }] }] }])

    expect(screen.getByRole('alert')).toHaveTextContent(text)
    expect(screen.getByRole('link', { name: 'Wedding App' })).toBeVisible()
    expect(screen.queryByText(/secret/)).not.toBeInTheDocument()
  })
})

describe('language buttons', () => {
  it('change every text and mark the current language', async () => {
    open('/')

    await userEvent.click(screen.getByRole('button', { name: 'සිංහල' }))

    expect(await screen.findByRole('heading', { level: 1 })).toHaveTextContent('ඔබේ විවාහයට')
    expect(document.title).toContain('විවාහ යෙදුම')
    expect(screen.getByRole('button', { name: 'සිංහල' })).toHaveAttribute('aria-pressed', 'true')
    expect(screen.getByRole('button', { name: 'English' })).toHaveAttribute('aria-pressed', 'false')
  })
})
