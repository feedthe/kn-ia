/**
 * Same rule as the backend's ApprovalPolicy: one approver for every started 1,000.
 * Used only to preview the number in the form. The backend is the source of truth.
 * Works in whole cents to avoid floating-point surprises (e.g. 1000.01).
 */
export function requiredApprovals(amount: number): number | null {
  if (!Number.isFinite(amount) || amount <= 0) return null;
  const cents = Math.round(amount * 100);
  return Math.max(1, Math.ceil(cents / 100_000));
}
