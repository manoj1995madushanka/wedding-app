import { beforeEach, describe, expect, it, vi } from 'vitest'
import { ApiError } from './ApiError.ts'
import { createApiClient } from './client.ts'

/** The real API has no calls yet, so these tests describe their own. */
type SamplePaths = {
  '/api/v1/samples': {
    get: { responses: { 200: { content: { 'application/json': { name: string } } } } }
    post: {
      requestBody: { content: { 'application/json': { name: string } } }
      responses: { 200: { content: { 'application/json': { name: string } } } }
    }
  }
}

const api = createApiClient<SamplePaths>()
const server = vi.fn<(request: Request) => Promise<Response>>()

const ok = () => Response.json({ name: 'Kandy' })
const problem = (status: number, body: object) =>
  new Response(JSON.stringify({ status, ...body }), {
    status,
    headers: { 'Content-Type': 'application/problem+json' },
  })

function setToken(value: string) {
  document.cookie = `XSRF-TOKEN=${value}`
}

function sentToken(call: number) {
  return server.mock.calls[call]?.[0].headers.get('X-XSRF-TOKEN')
}

beforeEach(() => {
  server.mockReset()
  vi.stubGlobal('fetch', server)
  document.cookie = 'XSRF-TOKEN=; max-age=0'
})

describe('API client', () => {
  it('returns the data of a successful call', async () => {
    server.mockResolvedValue(ok())

    const { data } = await api.GET('/api/v1/samples')

    expect(data).toEqual({ name: 'Kandy' })
  })

  it('sends the CSRF token with a change, but not with a read', async () => {
    setToken('token-1')
    server.mockImplementation(async () => ok())

    await api.POST('/api/v1/samples', { body: { name: 'Galle' } })
    await api.GET('/api/v1/samples')

    expect(sentToken(0)).toBe('token-1')
    expect(sentToken(1)).toBeNull()
  })

  it('repeats a change once with the new token when the old one was refused', async () => {
    server
      .mockImplementationOnce(async () => {
        setToken('token-2')
        return problem(403, { code: 'CSRF_INVALID' })
      })
      .mockResolvedValueOnce(ok())

    const { data } = await api.POST('/api/v1/samples', { body: { name: 'Galle' } })

    expect(data).toEqual({ name: 'Kandy' })
    expect(sentToken(1)).toBe('token-2')
    expect(await server.mock.calls[1]?.[0].json()).toEqual({ name: 'Galle' })
  })

  it('gives up when the new token is refused too', async () => {
    server.mockImplementation(async () => problem(403, { code: 'CSRF_INVALID' }))

    await expect(api.POST('/api/v1/samples', { body: { name: 'Galle' } })).rejects.toMatchObject({
      code: 'CSRF_INVALID',
    })
    expect(server).toHaveBeenCalledTimes(2)
  })

  it('throws the code and the rejected fields of an error', async () => {
    const errors = [{ field: 'name', code: 'NOT_BLANK' }]
    server.mockResolvedValue(problem(400, { code: 'VALIDATION_FAILED', errors }))

    const failure = await api.POST('/api/v1/samples', { body: { name: '' } }).catch((error) => error)

    expect(failure).toBeInstanceOf(ApiError)
    expect(failure).toMatchObject({ status: 400, code: 'VALIDATION_FAILED', errors })
  })

  it('uses the code UNKNOWN for an answer that is not from our backend', async () => {
    server.mockResolvedValue(new Response('<h1>Bad gateway</h1>', { status: 502 }))

    await expect(api.GET('/api/v1/samples')).rejects.toMatchObject({ status: 502, code: 'UNKNOWN' })
  })

  it('uses the code NETWORK_ERROR when no answer comes', async () => {
    server.mockRejectedValue(new TypeError('Failed to fetch'))

    await expect(api.GET('/api/v1/samples')).rejects.toMatchObject({ status: 0, code: 'NETWORK_ERROR' })
  })

  it('uses the code NETWORK_ERROR when the connection is lost halfway through an answer', async () => {
    const half = new ReadableStream({
      start(answer) {
        answer.enqueue(new TextEncoder().encode('{"name": "Ka'))
        answer.error(new TypeError('network error'))
      },
    })
    server.mockResolvedValue(new Response(half, { headers: { 'Content-Type': 'application/json' } }))

    await expect(api.GET('/api/v1/samples')).rejects.toMatchObject({ status: 0, code: 'NETWORK_ERROR' })
  })

  it('uses the code UNKNOWN when a public Wi-Fi login page answers instead', async () => {
    server.mockResolvedValue(new Response('<h1>Log in to Wi-Fi</h1>', { headers: { 'Content-Type': 'text/html' } }))

    await expect(api.GET('/api/v1/samples')).rejects.toMatchObject({ code: 'UNKNOWN' })
  })

  it('accepts an answer without content', async () => {
    server.mockResolvedValue(new Response(null, { status: 204 }))

    const { response } = await api.POST('/api/v1/samples', { body: { name: 'Galle' } })

    expect(response.status).toBe(204)
  })

  it('does not report a cancelled call as a network error', async () => {
    server.mockRejectedValue(new DOMException('Cancelled', 'AbortError'))

    await expect(api.GET('/api/v1/samples')).rejects.toMatchObject({ name: 'AbortError' })
  })
})
