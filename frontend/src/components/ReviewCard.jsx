import React from 'react'
import { Link } from 'react-router-dom'

function scoreColor(score) {
  if (score >= 80) return 'text-green-600 bg-green-50 border-green-200'
  if (score >= 50) return 'text-amber-600 bg-amber-50 border-amber-200'
  return 'text-red-600 bg-red-50 border-red-200'
}

export default function ReviewCard({ review }) {
  return (
    <Link
      to={`/reviews/${review.reviewId}`}
      className="block bg-white rounded-xl border border-slate-200 p-5 hover:shadow-md transition"
    >
      <div className="flex items-start justify-between">
        <div>
          <h3 className="font-semibold text-slate-800">{review.projectName}</h3>
          <p className="text-sm text-slate-500 mt-1 line-clamp-2">{review.summary}</p>
          <p className="text-xs text-slate-400 mt-2">
            {new Date(review.createdAt).toLocaleString()}
          </p>
        </div>
        <div className={`shrink-0 border rounded-full px-3 py-1 text-sm font-bold ${scoreColor(review.reviewScore)}`}>
          {review.reviewScore}/100
        </div>
      </div>
    </Link>
  )
}
