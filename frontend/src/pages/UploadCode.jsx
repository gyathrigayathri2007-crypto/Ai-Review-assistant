import React, { useState } from 'react'
import { useNavigate } from 'react-router-dom'
import api from '../api/axios.js'

export default function UploadCode() {
  const [mode, setMode] = useState('file') // 'file' | 'snippet'
  const [file, setFile] = useState(null)
  const [projectName, setProjectName] = useState('')
  const [code, setCode] = useState('')
  const [fileName, setFileName] = useState('Snippet.java')
  const [loading, setLoading] = useState(false)
  const [error, setError] = useState('')
  const navigate = useNavigate()

  const handleSubmit = async (e) => {
    e.preventDefault()
    setError('')
    setLoading(true)
    try {
      let res
      if (mode === 'file') {
        if (!file) {
          setError('Please choose a .java file or a .zip project to upload.')
          setLoading(false)
          return
        }
        const formData = new FormData()
        formData.append('file', file)
        formData.append('projectName', projectName || file.name)
        res = await api.post('/projects/upload', formData, {
          headers: { 'Content-Type': 'multipart/form-data' },
        })
      } else {
        res = await api.post('/projects/snippet', {
          code,
          fileName,
          projectName: projectName || 'Untitled Snippet',
        })
      }
      navigate(`/reviews/${res.data.id}`)
    } catch (err) {
      setError(err.response?.data?.message || 'Analysis failed. Please try again.')
    } finally {
      setLoading(false)
    }
  }

  return (
    <div className="max-w-3xl mx-auto px-6 py-8">
      <h1 className="text-2xl font-bold text-slate-800 mb-1">New Code Review</h1>
      <p className="text-slate-500 text-sm mb-6">
        Upload a Java file, a zipped project, or paste a snippet to analyze.
      </p>

      <div className="flex gap-2 mb-6">
        <button
          onClick={() => setMode('file')}
          className={`px-4 py-2 rounded-lg text-sm font-medium ${
            mode === 'file' ? 'bg-brand-600 text-white' : 'bg-white border border-slate-300 text-slate-600'
          }`}
        >
          Upload File / ZIP
        </button>
        <button
          onClick={() => setMode('snippet')}
          className={`px-4 py-2 rounded-lg text-sm font-medium ${
            mode === 'snippet' ? 'bg-brand-600 text-white' : 'bg-white border border-slate-300 text-slate-600'
          }`}
        >
          Paste Code Snippet
        </button>
      </div>

      {error && (
        <div className="mb-4 text-sm text-red-700 bg-red-50 border border-red-200 rounded-md px-3 py-2">
          {error}
        </div>
      )}

      <form onSubmit={handleSubmit} className="bg-white rounded-xl border border-slate-200 p-6 space-y-4">
        <div>
          <label className="text-sm font-medium text-slate-600">Project Name (optional)</label>
          <input
            value={projectName}
            onChange={(e) => setProjectName(e.target.value)}
            className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 focus:outline-none focus:ring-2 focus:ring-brand-500"
            placeholder="My Assignment"
          />
        </div>

        {mode === 'file' ? (
          <div>
            <label className="text-sm font-medium text-slate-600">Java file or ZIP</label>
            <input
              type="file"
              accept=".java,.zip"
              onChange={(e) => setFile(e.target.files[0])}
              className="mt-1 w-full text-sm"
            />
          </div>
        ) : (
          <>
            <div>
              <label className="text-sm font-medium text-slate-600">File name</label>
              <input
                value={fileName}
                onChange={(e) => setFileName(e.target.value)}
                className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 focus:outline-none focus:ring-2 focus:ring-brand-500"
              />
            </div>
            <div>
              <label className="text-sm font-medium text-slate-600">Code</label>
              <textarea
                value={code}
                onChange={(e) => setCode(e.target.value)}
                rows={14}
                className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 font-mono text-sm focus:outline-none focus:ring-2 focus:ring-brand-500"
                placeholder="Paste your Java code here..."
              />
            </div>
          </>
        )}

        <button
          type="submit"
          disabled={loading}
          className="w-full bg-brand-600 hover:bg-brand-700 text-white font-semibold py-2.5 rounded-lg transition disabled:opacity-60"
        >
          {loading ? 'Analyzing... this can take a bit for AI review' : 'Run Review'}
        </button>
      </form>
    </div>
  )
}
