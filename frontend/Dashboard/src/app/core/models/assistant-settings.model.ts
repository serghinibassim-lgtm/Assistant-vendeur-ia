export interface AssistantSettings {
  enabled: boolean;
  systemPrompt: string;
  fallbackMessage: string;
  historyLimit: number;
  maxSearchResults: number;
  pendingOrderTtlMinutes: number;
}
