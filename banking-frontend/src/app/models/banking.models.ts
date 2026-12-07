export type TypePersonne = 'PHYSIQUE' | 'MORALE';
export type TransferType = 'NORMAL' | 'INSTANTANE';
export type TransferStatus = 'PENDING' | 'EXECUTED' | 'REJECTED' | 'CANCELED';

export interface Beneficiary {
  id: string;
  nom: string;
  prenom: string;
  rib: string;
  typePersonne: TypePersonne;
  ownerUsername: string;
}

export interface CreateBeneficiaryPayload {
  nom: string;
  prenom: string;
  rib: string;
  typePersonne: TypePersonne;
}

export interface UpdateBeneficiaryPayload extends CreateBeneficiaryPayload {
  beneficiaryId: string;
}

export interface Transfer {
  id: string;
  beneficiaryId: string;
  ribCompteDebite: string;
  montant: number;
  description: string;
  date: string;
  type: TransferType;
  etat: TransferStatus;
  statusReason?: string;
  ownerUsername: string;
}

export interface CreateTransferPayload {
  beneficiaryId: string;
  ribCompteDebite: string;
  montant: number;
  description: string;
  type: TransferType;
}

export interface ChangeTransferStatusPayload {
  transferId: string;
  newStatus: TransferStatus;
  reason?: string;
}

export interface DomainEventRecord {
  identifier?: string;
  timestamp?: string;
  payloadType?: string;
  type?: string;
  payload: Record<string, unknown>;
}

export interface ChatResponse {
  reply: string;
  mode: 'LLM' | 'DEMO_LOCAL';
  toolsCalled: string[];
  mcpTrace: string[];
  timestamp: string;
}

export interface McpToolSummary {
  name: string;
  description: string;
}
