import React from 'react'
import { Link, useNavigate } from 'react-router-dom'

export default function Navbar() {
  const navigate = useNavigate()
  const user = JSON.parse(localStorage.getItem('user') || 'null')

  const logout = () => {
    localStorage.removeItem('token')
    localStorage.removeItem('user')
    navigate('/login')
  }

  return (
    <nav className="bg-white border-b border-slate-200 px-6 py-4 flex items-center justify-between shadow-sm">
      <Link to="/" className="text-lg font-bold text-brand-700 flex items-center gap-2">
        <span className="inline-block w-2.5 h-2.5 rounded-full bg-brand-500"></span>
        AI Code Review Assistant
      </Link>
      <div className="flex items-center gap-4">
        <Link to="/" className="text-sm font-medium text-slate-600 hover:text-brand-600">
          Dashboard
        </Link>
        <Link to="/upload" className="text-sm font-medium text-slate-600 hover:text-brand-600">
          New Review
        </Link>
        {user && <span className="text-sm text-slate-400">Hi, {user.name}</span>}
        <button
          onClick={logout}
          className="text-sm font-medium px-3 py-1.5 rounded-md bg-slate-100 hover:bg-slate-200 text-slate-700"
        >
          Logout
        </button>
      </div>
    </nav>
  )
}
