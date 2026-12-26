import createClient from 'openapi-fetch'
import { ApiError } from './ApiError.ts'
import type { paths } from './schema.d.ts'

const READS = ['GET', 'HEAD', 'OPTIONS']

/** Every call either returns its data or throws an {@link ApiError}. */
export function createApiClient<Paths extends object>() {
  return createClient<Paths>({ baseUrl: window.location.origin, fetch: send })
}

export const api = createApiClient<paths>()

async function send(request: Request): Promise<Response> {
  const copy = request.clone()
  try {
    return await sendOnce(request)
  } catch (error) {
    // The backend refused before doing anything, and its answer brought a new token. This happens after login.
    if (error instanceof ApiError && error.code === 'CSRF_INVALID') {
      return sendOnce(copy)
    }
    throw error
  }
}

async function sendOnce(request: Request): Promise<Response> {
  const token = document.cookie.match(/(?:^|; )XSRF-TOKEN=([^;]+)/)?.[1]
  if (token && !READS.includes(request.method)) {
    request.headers.set('X-XSRF-TOKEN', token)
  }
  let response: Response
  try {
    const answer = await fetch(request)
    // Read all of it here, so that a connection lost halfway is a network error too.
    const body = await answer.arrayBuffer()
    response = new Response(body.byteLength > 0 ? body : null, answer)
  } catch (error) {
    if (error instanceof DOMException && error.name === 'AbortError') {
      throw error
    }
    throw new ApiError({ status: 0, code: 'NETWORK_ERROR' }, { cause: error })
  }
  // Our API never sends HTML. A public Wi-Fi login page does, with status 200.
  const isWebPage = response.headers.get('Content-Type')?.startsWith('text/html')
  if (!response.ok || isWebPage) {
    throw await ApiError.from(response)
  }
  return response
}
