import { useState } from 'react'
import { rateJoke, type Rating } from './api'

const THANKS_TEXT = 'Thanks for the feedback!'
const RATING_ERROR_TEXT = "Couldn't save your rating. Please try again."

const OPTIONS: { rating: Rating; label: string; icon: string }[] = [
  { rating: 'up', label: 'Thumbs up', icon: '👍' },
  { rating: 'down', label: 'Thumbs down', icon: '👎' },
]

/** Lets the user rate one joke, once. Mount a new instance for each joke. */
function JokeRating() {
  // Set as soon as a button is clicked, and cleared again if saving fails.
  const [selected, setSelected] = useState<Rating | null>(null)
  const [message, setMessage] = useState('')

  async function handleRate(rating: Rating) {
    setSelected(rating)
    setMessage('')
    try {
      await rateJoke(rating)
      setMessage(THANKS_TEXT)
    } catch {
      setSelected(null)
      setMessage(RATING_ERROR_TEXT)
    }
  }

  return (
    <div className="rating">
      <div className="rating-buttons" role="group" aria-label="Rate this joke">
        {OPTIONS.map(({ rating, label, icon }) => (
          <button
            key={rating}
            type="button"
            aria-label={label}
            aria-pressed={selected === rating}
            disabled={selected !== null}
            onClick={() => handleRate(rating)}
          >
            {icon}
          </button>
        ))}
      </div>
      <p className="rating-message" role="status">
        {message}
      </p>
    </div>
  )
}

export default JokeRating
