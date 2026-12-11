type FormMessageProps = {
  message: string
  className: string
}

export function FormError({ message, className }: FormMessageProps) {
  if (!message) {
    return null
  }

  return <p className={className} role="alert">{message}</p>
}

export function FormSuccess({ message, className }: FormMessageProps) {
  if (!message) {
    return null
  }

  return <p className={className} role="status">{message}</p>
}

type SubmitButtonContentProps = {
  isSubmitting: boolean
  submittingLabel: string
  label: string
  showArrow?: boolean
}

export function SubmitButtonContent({
  isSubmitting,
  submittingLabel,
  label,
  showArrow = false,
}: SubmitButtonContentProps) {
  if (isSubmitting) {
    return submittingLabel
  }
  if (showArrow) {
    return <>{label} <span aria-hidden="true">↗</span></>
  }

  return label
}
