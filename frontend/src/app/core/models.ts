export type PersonType = 'PHYSICAL' | 'LEGAL';
export type TransferType = 'NORMAL' | 'INSTANT';
export type TransferStatus = 'PENDING' | 'EXECUTED' | 'REJECTED' | 'CANCELED';

export interface Beneficiary {
  id: string;
  firstName: string;
  lastName: string;
  rib: string;
  type: PersonType;
}

export type BeneficiaryRequest = Omit<Beneficiary, 'id'>;

export interface Transfer {
  id: string;
  beneficiaryId: string;
  sourceRib: string;
  amount: number;
  description: string | null;
  date: string;
  type: TransferType;
  status: TransferStatus;
}

export interface TransferRequest {
  beneficiaryId: string;
  sourceRib: string;
  amount: number | null;
  description: string;
  type: TransferType;
}

export interface StoredEvent {
  sequence: number;
  type: string;
  timestamp: string;
  payload: Record<string, unknown>;
}

export const PERSON_TYPE_LABELS: Record<PersonType, string> = {
  PHYSICAL: 'Personne physique',
  LEGAL: 'Personne morale',
};

export const STATUS_LABELS: Record<TransferStatus, string> = {
  PENDING: 'En attente',
  EXECUTED: 'Exécuté',
  REJECTED: 'Rejeté',
  CANCELED: 'Annulé',
};

/** Transitions autorisées (miroir des règles de l'agrégat, le serveur reste l'autorité). */
export const NEXT_STATUSES: Record<TransferStatus, TransferStatus[]> = {
  PENDING: ['EXECUTED', 'REJECTED', 'CANCELED'],
  EXECUTED: [],
  REJECTED: [],
  CANCELED: [],
};
