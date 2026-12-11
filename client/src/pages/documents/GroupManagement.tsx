import useGroupManagement from './useGroupManagement'
import GroupCreationForm from './components/GroupCreationForm'
import GroupErrorMessage from './components/GroupErrorMessage'
import GroupListContent from './components/GroupListContent'

type GroupManagementProps = {
  documentId: string
}

function GroupManagement({ documentId }: GroupManagementProps) {
  const state = useGroupManagement(documentId)

  return (
    <section aria-labelledby="group-management-heading" className="mt-10 rounded-2xl border border-black/10 bg-white p-6 shadow-[0_20px_60px_rgba(66,55,96,0.06)] sm:p-8">
      <h2 className="font-display text-xl font-semibold" id="group-management-heading">Access groups</h2>
      <p className="mt-2 text-sm leading-6 text-[#77747b]">Create and manage groups that can be used to organize document access.</p>

      <GroupCreationForm
        description={state.description}
        groupName={state.groupName}
        isSaving={state.isSaving}
        onDescriptionChange={state.setDescription}
        onGroupNameChange={state.setGroupName}
        onSubmit={state.createGroup}
      />
      <GroupErrorMessage message={state.error} />
      <GroupListContent documentId={documentId} state={state} />
    </section>
  )
}

export default GroupManagement
