export type DocumentSettingsSection = 'access' | 'merge-gates' | 'ai' | 'audit' | 'reports'

/** The sections a user can open: audit logs and reports need the EXPORT_REPORTS permission (FR-7.7). */
export function settingsSections(canExportReports: boolean): DocumentSettingsSection[] {
  return canExportReports ? ['access', 'merge-gates', 'ai', 'audit', 'reports'] : ['access', 'merge-gates', 'ai']
}
