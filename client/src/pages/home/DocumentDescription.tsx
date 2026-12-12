type DocumentDescriptionProps = {
  description?: string
}

function DocumentDescription({ description }: DocumentDescriptionProps) {
  if (!description) {
    return null
  }

  return <p className="mt-2 line-clamp-3 text-sm leading-6 text-[#77747b]">{description}</p>
}

export default DocumentDescription
