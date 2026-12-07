// TypeScript mirrors of the backend DTOs (see backend/.../dto).

export type ApplicationStatus = 'PENDING' | 'APPROVED' | 'REJECTED';
export type DecisionType = 'APPROVE' | 'REJECT';
export type Role = 'REQUESTER' | 'APPROVER';

export interface CurrentUser {
  username: string;
  roles: Role[];
}

/** A category or cost center, identified by its business code (e.g. "IT", "IT-100"). */
export interface Reference {
  code: string;
  name: string;
}

export interface Decision {
  approver: string;
  decision: DecisionType;
  comment: string | null;
  decidedAt: string;
}

export interface ApplicationSummary {
  id: number;
  title: string;
  amount: number;
  currency: string;
  category: Reference;
  requester: string;
  status: ApplicationStatus;
  requiredApprovals: number;
  approvalCount: number;
  createdAt: string;
  finalizedAt: string | null;
  canDecide: boolean;
}

export interface ApplicationDetail extends ApplicationSummary {
  description: string;
  costCenter: Reference;
  decisions: Decision[];
}

export interface Page<T> {
  content: T[];
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
}

export interface CostCenter {
  code: string;
  name: string;
}

export interface Category {
  code: string;
  name: string;
  costCenters: CostCenter[];
}

export interface Catalog {
  categories: Category[];
  currencies: string[];
}

export interface CreateApplicationRequest {
  title: string;
  description: string;
  amount: number;
  currency: string;
  categoryCode: string;
  costCenterCode: string;
}

export interface DecisionRequest {
  decision: DecisionType;
  comment?: string;
}
