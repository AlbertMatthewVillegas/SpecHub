function GroupErrorMessage({ message }: { message: string }) {
  if (!message) {
    return null
  }
  return <p className="mt-4 text-sm text-red-700" role="alert">{message}</p>
}

export default GroupErrorMessage
