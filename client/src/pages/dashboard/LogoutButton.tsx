import useLogout from './useLogout'

function LogoutButton() {
  const { error, handleLogout, isLoggingOut } = useLogout()

  return (
    <div className="flex flex-col items-end gap-1">
      <button
        className="rounded-lg border border-[#26443c] px-4 py-2 text-sm font-semibold text-[#26443c] transition hover:bg-[#26443c] hover:text-white disabled:cursor-not-allowed disabled:opacity-60"
        disabled={isLoggingOut}
        onClick={handleLogout}
        type="button"
      >
        {isLoggingOut ? 'Logging out...' : 'Log out'}
      </button>
      {error && <p className="text-xs text-red-700" role="alert">{error}</p>}
    </div>
  )
}

export default LogoutButton
