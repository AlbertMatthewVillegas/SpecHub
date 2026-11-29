const complianceService = {
  /** FR-5.1 (Must): Create a compliance rule. */
  createComplianceRule: (): void => undefined,
  /** FR-5.1 (Must): Update a compliance rule. */
  updateComplianceRule: (): void => undefined,
  /** FR-5.1 (Must): Enable or disable a compliance rule. */
  setRuleEnabled: (): void => undefined,
  /** FR-5.2 (Must): Evaluate a compliance rule. */
  evaluateRule: (): void => undefined,
  /** FR-5.3 (Must): Set rule severity. */
  setRuleSeverity: (): void => undefined,
  /** FR-5.4 (Must): Run checks on commit. */
  runChecksOnCommit: (): void => undefined,
  /** FR-5.4 (Must): Run checks on a change request. */
  runChecksOnChangeRequest: (): void => undefined,
  /** FR-5.5 (Must): Get compliance check results. */
  getCheckResults: (): void => undefined,
  /** FR-5.6 (Should): Get rule version history. */
  getRuleVersionHistory: (): void => undefined,
  /** FR-5.6 (Should): Get rules in force at a point in time. */
  getRulesInForceAt: (): void => undefined,
  /** FR-5.7 (Should): Re-run compliance checks on demand. */
  rerunChecks: (): void => undefined,
}

export default complianceService
