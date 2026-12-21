import { render, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { afterEach, beforeEach, expect, test, vi } from 'vitest'
import App from './App'

const ERROR_TEXT = "Couldn't come up with a joke right now. Please try again."
const INVALID_TOPIC_TEXT = 'Please enter a topic of 1 to 100 characters.'

const fetchMock = vi.fn<typeof fetch>()

function jsonResponse(status: number, body: unknown): Response {
  return new Response(JSON.stringify(body), {
    status,
    headers: { 'Content-Type': 'application/json' },
  })
}

beforeEach(() => {
  fetchMock.mockReset()
  vi.stubGlobal('fetch', fetchMock)
})

afterEach(() => {
  vi.unstubAllGlobals()
})

function jokeButton() {
  return screen.getByRole('button', { name: /tell me a joke|thinking/i })
}

function topicField() {
  return screen.getByRole('textbox', { name: 'Topic' })
}

async function askForJoke(topic = 'cats') {
  await userEvent.clear(topicField())
  await userEvent.type(topicField(), topic)
  await userEvent.click(screen.getByRole('button', { name: 'Tell me a joke' }))
}

test('shows a joke after clicking', async () => {
  fetchMock.mockResolvedValueOnce(jsonResponse(200, { joke: 'A joke.' }))
  render(<App />)

  await askForJoke()

  expect(await screen.findByText('A joke.')).toBeInTheDocument()
  expect(fetchMock).toHaveBeenCalledWith('/api/joke?topic=cats')
})

test('disables button while loading', async () => {
  fetchMock.mockReturnValueOnce(new Promise<Response>(() => {}))
  render(<App />)

  await askForJoke()

  const button = jokeButton()
  expect(button).toHaveTextContent('Thinking…')
  expect(button).toBeDisabled()
  await userEvent.click(button)
  expect(fetchMock).toHaveBeenCalledTimes(1)
})

test('shows error on 502 JSON', async () => {
  fetchMock.mockResolvedValueOnce(jsonResponse(502, { error: 'upstream' }))
  render(<App />)

  await askForJoke()

  expect(await screen.findByRole('alert')).toHaveTextContent(ERROR_TEXT)
})

test('shows error on non-JSON 500', async () => {
  fetchMock.mockResolvedValueOnce(new Response('<html>Proxy error</html>', { status: 500 }))
  render(<App />)

  await askForJoke()

  expect(await screen.findByRole('alert')).toHaveTextContent(ERROR_TEXT)
})

test('shows error on 200 with missing joke', async () => {
  fetchMock.mockResolvedValueOnce(jsonResponse(200, { joke: '' }))
  render(<App />)

  await askForJoke()

  expect(await screen.findByRole('alert')).toHaveTextContent(ERROR_TEXT)
})

test('shows error when fetch rejects', async () => {
  fetchMock.mockRejectedValueOnce(new TypeError('Failed to fetch'))
  render(<App />)

  await askForJoke()

  expect(await screen.findByRole('alert')).toHaveTextContent(ERROR_TEXT)
})

test('retry after error clears the error', async () => {
  fetchMock
    .mockResolvedValueOnce(jsonResponse(502, { error: 'upstream' }))
    .mockResolvedValueOnce(jsonResponse(200, { joke: 'A joke.' }))
  render(<App />)

  await askForJoke()
  await screen.findByRole('alert')
  await askForJoke()

  expect(await screen.findByText('A joke.')).toBeInTheDocument()
  expect(screen.queryByRole('alert')).not.toBeInTheDocument()
})

test('failure after a joke replaces it', async () => {
  fetchMock
    .mockResolvedValueOnce(jsonResponse(200, { joke: 'A joke.' }))
    .mockResolvedValueOnce(jsonResponse(502, { error: 'upstream' }))
  render(<App />)

  await askForJoke()
  await screen.findByText('A joke.')
  await askForJoke()

  expect(await screen.findByRole('alert')).toHaveTextContent(ERROR_TEXT)
  expect(screen.queryByText('A joke.')).not.toBeInTheDocument()
})

test('disables button until a topic is entered', async () => {
  render(<App />)
  expect(jokeButton()).toBeDisabled()

  await userEvent.type(topicField(), '   {Enter}')
  expect(jokeButton()).toBeDisabled()
  await userEvent.click(jokeButton())
  expect(fetchMock).not.toHaveBeenCalled()

  await userEvent.type(topicField(), 'cats')
  expect(jokeButton()).toBeEnabled()
})

test('pressing Enter in the topic field requests a joke', async () => {
  fetchMock.mockResolvedValueOnce(jsonResponse(200, { joke: 'A joke.' }))
  render(<App />)

  await userEvent.type(topicField(), 'cats{Enter}')

  expect(await screen.findByText('A joke.')).toBeInTheDocument()
  expect(fetchMock).toHaveBeenCalledExactlyOnceWith('/api/joke?topic=cats')
})

test('trims and encodes the topic', async () => {
  fetchMock.mockResolvedValueOnce(jsonResponse(200, { joke: 'A joke.' }))
  render(<App />)

  await askForJoke('  cats & dogs  ')

  expect(await screen.findByText('A joke.')).toBeInTheDocument()
  expect(fetchMock).toHaveBeenCalledWith('/api/joke?topic=cats+%26+dogs')
})

test('limits the topic to 100 characters', async () => {
  render(<App />)

  await userEvent.type(topicField(), 'a'.repeat(101))

  expect(topicField()).toHaveValue('a'.repeat(100))
})

test('keeps the topic after showing a joke', async () => {
  fetchMock.mockResolvedValueOnce(jsonResponse(200, { joke: 'A joke.' }))
  render(<App />)

  await askForJoke()

  expect(await screen.findByText('A joke.')).toBeInTheDocument()
  expect(topicField()).toHaveValue('cats')
})

test('shows topic error on 400 and clears it on a successful retry', async () => {
  fetchMock
    .mockResolvedValueOnce(jsonResponse(400, { error: 'bad topic' }))
    .mockResolvedValueOnce(jsonResponse(200, { joke: 'A joke.' }))
  render(<App />)

  await askForJoke()
  expect(await screen.findByRole('alert')).toHaveTextContent(INVALID_TOPIC_TEXT)

  await askForJoke()
  expect(await screen.findByText('A joke.')).toBeInTheDocument()
  expect(screen.queryByRole('alert')).not.toBeInTheDocument()
})
