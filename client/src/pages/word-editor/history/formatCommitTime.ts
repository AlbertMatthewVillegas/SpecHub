export function formatCommitTime(value: string | null) {
  if (!value) {
    return 'Unknown time'
  }
  return new Date(value).toLocaleString(undefined, {
    month: 'short',
    day: 'numeric',
    year: 'numeric',
    hour: 'numeric',
    minute: '2-digit',
  })
}

export default formatCommitTime
