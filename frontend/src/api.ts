/** The backend rejected the topic as missing, blank or too long. */
export class InvalidTopicError extends Error {}

/**
 * Fetches a freshly generated joke about the topic. Throws InvalidTopicError if the backend
 * rejects the topic, and a plain Error on any other failure or unusable response.
 */
export async function fetchJoke(topic: string): Promise<string> {
  const response = await fetch(`/api/joke?${new URLSearchParams({ topic })}`)
  if (response.status === 400) {
    throw new InvalidTopicError('Joke request was rejected because of its topic')
  }
  if (!response.ok) {
    throw new Error(`Joke request failed with status ${response.status}`)
  }
  const body: unknown = await response.json()
  const joke = (body as { joke?: unknown } | null)?.joke
  if (typeof joke !== 'string' || joke.trim() === '') {
    throw new Error('Joke response had no joke')
  }
  return joke
}

export type Rating = 'up' | 'down'

/** Records whether the user liked a joke. Throws an Error if the backend did not accept it. */
export async function rateJoke(rating: Rating): Promise<void> {
  const response = await fetch('/api/joke/rating', {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ rating }),
  })
  if (!response.ok) {
    throw new Error(`Rating request failed with status ${response.status}`)
  }
}
