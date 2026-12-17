export type ConversationStatus = 'AI_ACTIVE' | 'WAITING_AGENT' | 'HUMAN_ACTIVE' | 'CLOSED';

export type SenderType = 'CUSTOMER' | 'AI' | 'HUMAN' | 'SYSTEM';

export type MessageType = 'TEXT' | 'IMAGE' | 'AUDIO' | 'DOCUMENT';

export interface Conversation {
  id: number;
  customerId: number;
  customerName: string | null;
  status: ConversationStatus;
  assignedAgentId: string | null;
  assignedAgentName: string | null;
  createdAt: string;
  updatedAt: string;
}

export interface ChatMessage {
  id: number;
  conversationId: number;
  senderType: SenderType;
  messageType: MessageType;
  content: string;
  sentById: string | null;
  sentByName: string | null;
  telegramMessageId: number | null;
  createdAt: string;
}
