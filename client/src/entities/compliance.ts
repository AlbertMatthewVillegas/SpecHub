import type { CheckResultStatus, CheckTrigger, ISODateString, RuleSeverity, RuleType, UUID } from "./common";

/* ───────────── Compliance (Feature 5) ───────────── */

export interface ComplianceRule {
  id: UUID;
  documentId?: UUID; // undefined => organisation-wide
  name: string;
  description?: string;
  type: RuleType;
  severity: RuleSeverity;
  isEnabled: boolean;
  currentVersionId: UUID;
  createdById: UUID;
  createdAt: ISODateString;
}

/** Immutable rule history so results map to the rules in force (FR-5.6). */
export interface ComplianceRuleVersion {
  id: UUID;
  ruleId: UUID;
  versionNumber: number;
  /** Rule parameters, e.g. { heading: "Scope" }, { pattern: "...", maxGradeLevel: 12 } */
  config: Record<string, unknown>;
  severity: RuleSeverity;
  isEnabled: boolean;
  changedById: UUID;
  changedAt: ISODateString;
}

/** One automated run, triggered by commit / CR / manual re-run. */
export interface ComplianceCheckRun {
  id: UUID;
  documentId: UUID;
  commitId: UUID;
  changeRequestId?: UUID;
  trigger: CheckTrigger;
  triggeredById?: UUID;
  passedGating: boolean;
  startedAt: ISODateString;
  completedAt?: ISODateString; // within 30s (NFR-PERF.4)
}

export interface ComplianceCheckResult {
  id: UUID;
  runId: UUID;
  ruleVersionId: UUID;
  status: CheckResultStatus;
  severity: RuleSeverity;
  blockId?: UUID; // location of the problem (FR-5.5)
  locationStart?: number;
  locationEnd?: number;
  explanation: string;
}

/** Advisory LLM check; must be human-confirmed before it counts. */
export interface AiCheckRecord {
  id: UUID;
  resultId: UUID; // ComplianceCheckResult
  model: string;
  prompt: string;
  output: string;
  confirmedById?: UUID;
  confirmedAt?: ISODateString;
  createdAt: ISODateString;
}
