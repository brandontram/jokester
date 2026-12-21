import { useState, type SubmitEvent } from 'react'
import { fetchJoke, InvalidTopicError } from './api'
import JokeRating from './JokeRating'
import './App.css'

const ERROR_TEXT = "Couldn't come up with a joke right now. Please try again."
// Keep in step with MAX_TOPIC_LENGTH in the backend's JokeController.
const MAX_TOPIC_LENGTH = 100
const INVALID_TOPIC_TEXT = `Please enter a topic of 1 to ${MAX_TOPIC_LENGTH} characters.`

function App() {
  const [topic, setTopic] = useState('')
  const [joke, setJoke] = useState<string | null>(null)
  const [error, setError] = useState<string | null>(null)
  const [loading, setLoading] = useState(false)

  async function handleSubmit(event: SubmitEvent<HTMLFormElement>) {
    event.preventDefault()
    setLoading(true)
    setJoke(null)
    setError(null)
    try {
      setJoke(await fetchJoke(topic.trim()))
    } catch (e) {
      setError(e instanceof InvalidTopicError ? INVALID_TOPIC_TEXT : ERROR_TEXT)
    } finally {
      setLoading(false)
    }
  }

  return (
    <main className="card">
      <h1>Jokester</h1>
      <form className="joke-form" onSubmit={handleSubmit}>
        <label htmlFor="topic">Topic</label>
        <input
          id="topic"
          type="text"
          value={topic}
          onChange={(event) => setTopic(event.target.value)}
          maxLength={MAX_TOPIC_LENGTH}
        />
        <button type="submit" disabled={loading || topic.trim() === ''} aria-busy={loading}>
          {loading ? 'Thinking…' : 'Tell me a joke'}
        </button>
      </form>
      {joke && (
        <>
          <blockquote className="joke">{joke}</blockquote>
          <JokeRating />
        </>
      )}
      {error && (
        <p className="error" role="alert">
          {error}
        </p>
      )}
    </main>
  )
}

export default App
