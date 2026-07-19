import React, { useEffect, useState } from 'react'
import { Link } from 'react-router-dom'
import api from '../api/axios.js'
import ReviewCard from '../components/ReviewCard.jsx'

export default function Dashboard() {
  const [reviews, setReviews] = useState([])
  const [search, setSearch] = useState('')
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState('')

  const fetchReviews = async (searchTerm = '') => {
    setLoading(true)
    try {
      const res = await api.get('/reviews', { params: searchTerm ? { search: searchTerm } : {} })
      setReviews(res.data)
    } catch (err) {
      setError('Could not load reviews.')
    } finally {
      setLoading(false)
    }
  }

  useEffect(() => {
    fetchReviews()
  }, [])

  const handleSearch = (e) => {
    e.preventDefault()
    fetchReviews(search)
  }

  return (
    <div className="max-w-5xl mx-auto px-6 py-8">
      <div className="flex items-center justify-between mb-6">
        <div>
          <h1 className="text-2xl font-bold text-slate-800">Review Dashboard</h1>
          <p className="text-slate-500 text-sm mt-1">Your past code reviews at a glance</p>
        </div>
        <Link
          to="/upload"
          className="bg-brand-600 hover:bg-brand-700 text-white font-semibold px-4 py-2 rounded-lg text-sm"
        >
          + New Review
        </Link>
      </div>

      <form onSubmit={handleSearch} className="mb-6 flex gap-2">
        <input
          value={search}
          onChange={(e) => setSearch(e.target.value)}
          placeholder="Search by project name or summary..."
          className="flex-1 rounded-lg border border-slate-300 px-3 py-2 focus:outline-none focus:ring-2 focus:ring-brand-500"
        />
        <button className="px-4 py-2 rounded-lg bg-slate-800 text-white text-sm font-medium">
          Search
        </button>
      </form>

      {error && <p className="text-red-600 text-sm mb-4">{error}</p>}

      {loading ? (
        <p className="text-slate-500 text-sm">Loading reviews...</p>
      ) : reviews.length === 0 ? (
        <div className="text-center bg-white border border-dashed border-slate-300 rounded-xl py-16">
          <p className="text-slate-500">No reviews yet.</p>
          <Link to="/upload" className="text-brand-600 font-medium hover:underline text-sm">
            Submit your first code for review →
          </Link>
        </div>
      ) : (
        <div className="grid gap-4">
          {reviews.map((r) => (
            <ReviewCard key={r.reviewId} review={r} />
          ))}
        </div>
      )}
    </div>
  )
}
