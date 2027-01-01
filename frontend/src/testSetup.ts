import '@testing-library/jest-dom/vitest'
import { cleanup } from '@testing-library/react'
import { afterEach } from 'vitest'
import { configure } from '@testing-library/react'

afterEach(cleanup)

// Pages are downloaded when they are first opened. On a busy computer that takes longer than the usual second.
configure({ asyncUtilTimeout: 5000 })
