import React, { useEffect, useState } from 'react'
import { useParams, useNavigate } from 'react-router-dom'
import api from '../api/axios.js'

const SEVERITY_STYLES = {
  CRITICAL: 'bg-red-100 text-red-700 border-red-300',
  HIGH: 'bg-orange-100 text-orange-700 border-orange-300',
  MEDIUM: 'bg-amber-100 text-amber-700 border-amber-300',
  LOW: 'bg-blue-100 text-blue-700 border-blue-300',
  INFO: 'bg-slate-100 text-slate-600 border-slate-300',
}

export default function ReviewDetail() {
  const { reviewId } = useParams()
  const navigate = useNavigate()
  const [review, setReview] = useState(null)
  const [error, setError] = useState('')
  const [filterSeverity, setFilterSeverity] = useState('ALL')

  useEffect(() => {
    api
      .get(`/reviews/${reviewId}`)
      .then((res) => setReview(res.data))
      .catch(() => setError('Could not load this review.'))
  }, [reviewId])

  const handleDelete = async () => {
    if (!confirm('Delete this review permanently?')) return
    await api.delete(`/reviews/${reviewId}`)
    navigate('/')
  }

  const handleExport = async () => {
    try {
      const res = await api.get(`/reviews/${reviewId}/export/pdf`, { responseType: 'blob' })
      const url = window.URL.createObjectURL(new Blob([res.data], { type: 'application/pdf' }))
      const link = document.createElement('a')
      link.href = url
      link.download = `review_${reviewId}.pdf`
      document.body.appendChild(link)
      link.click()
      link.remove()
      window.URL.revokeObjectURL(url)
    } catch (err) {
      alert('Could not export PDF. Please try again.')
    }
  }

  if (error) return <p className="text-center text-red-600 mt-10">{error}</p>
  if (!review) return <p className="text-center text-slate-500 mt-10">Loading review...</p>

  const findings =
    filterSeverity === 'ALL' ? review.findings : review.findings.filter((f) => f.severity === filterSeverity)

  return (
    <div className="max-w-4xl mx-auto px-6 py-8">
      <div className="flex items-start justify-between mb-6">
        <div>
          <h1 className="text-2xl font-bold text-slate-800">{review.projectName}</h1>
          <p className="text-slate-500 text-sm mt-1">
            Reviewed on {new Date(review.createdAt).toLocaleString()}
          </p>
        </div>
        <div className="flex gap-2">
          <button
            onClick={handleExport}
            className="px-3 py-2 rounded-lg bg-slate-800 text-white text-sm font-medium"
          >
            Export PDF
          </button>
          <button
            onClick={handleDelete}
            className="px-3 py-2 rounded-lg bg-red-50 text-red-600 border border-red-200 text-sm font-medium"
          >
            Delete
          </button>
        </div>
      </div>

      <div className="grid grid-cols-2 sm:grid-cols-4 gap-4 mb-6">
        <MetricBox label="Quality Score" value={`${review.reviewScore}/100`} highlight />
        <MetricBox label="Classes" value={review.numClasses} />
        <MetricBox label="Methods" value={review.numMethods} />
        <MetricBox label="Lines of Code" value={review.linesOfCode} />
        <MetricBox label="Avg Method Length" value={review.averageMethodLength} />
        <MetricBox label="Cyclomatic Complexity" value={review.cyclomaticComplexity} />
        <MetricBox label="Maintainability Index" value={review.maintainabilityIndex} />
      </div>

      <div className="bg-white rounded-xl border border-slate-200 p-5 mb-6">
        <h2 className="font-semibold text-slate-800 mb-2">Summary</h2>
        <p className="text-sm text-slate-600 whitespace-pre-line">{review.summary}</p>
      </div>

      <div className="flex items-center justify-between mb-3">
        <h2 className="font-semibold text-slate-800">Findings ({findings.length})</h2>
        <select
          value={filterSeverity}
          onChange={(e) => setFilterSeverity(e.target.value)}
          className="text-sm border border-slate-300 rounded-lg px-2 py-1"
        >
          <option value="ALL">All severities</option>
          <option value="CRITICAL">Critical</option>
          <option value="HIGH">High</option>
          <option value="MEDIUM">Medium</option>
          <option value="LOW">Low</option>
          <option value="INFO">Info</option>
        </select>
      </div>

      <div className="space-y-3">
        {findings.length === 0 && (
          <p className="text-sm text-slate-500 bg-white border border-slate-200 rounded-xl p-5">
            No findings for this filter. Nice and clean!
          </p>
        )}
        {findings.map((f, idx) => (
          <div key={idx} className="bg-white rounded-xl border border-slate-200 p-4">
            <div className="flex items-center gap-2 mb-1">
              <span
                className={`text-xs font-bold border rounded-full px-2 py-0.5 ${SEVERITY_STYLES[f.severity] || SEVERITY_STYLES.INFO}`}
              >
                {f.severity}
              </span>
              <span className="text-xs text-slate-400">{f.source === 'AI' ? 'AI Review' : 'Static Analysis'}</span>
              {f.fileName && (
                <span className="text-xs text-slate-400">
                  {f.fileName}
                  {f.lineNumber ? `:${f.lineNumber}` : ''}
                </span>
              )}
            </div>
            <h3 className="font-medium text-slate-800">{f.issue}</h3>
            {f.explanation && <p className="text-sm text-slate-600 mt-1">{f.explanation}</p>}
            {f.suggestion && (
              <p className="text-sm text-brand-700 mt-1">
                <span className="font-medium">Suggestion: </span>
                {f.suggestion}
              </p>
            )}
          </div>
        ))}
      </div>
    </div>
  )
}

function MetricBox({ label, value, highlight }) {
  return (
    <div
      className={`rounded-xl border p-4 text-center ${
        highlight ? 'bg-brand-50 border-brand-200' : 'bg-white border-slate-200'
      }`}
    >
      <p className="text-xl font-bold text-slate-800">{value}</p>
      <p className="text-xs text-slate-500 mt-1">{label}</p>
    </div>
  )
}