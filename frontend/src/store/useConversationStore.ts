import { create } from 'zustand';
import type { ConversationState } from '../types/conversation';

export const useConversationStore = create<ConversationState>(set => ({
  profileId: null,
  chatSessionId: null,
  character: null,
  connectionStatus: 'idle',
  messages: [],
  errorMessage: null,
  addConversationPair: (user, system) =>
    set(state => ({
      messages: [...state.messages, user, system],
      errorMessage: null,
    })),
  clearChatSessionId: () =>
    set({ chatSessionId: null, profileId: null, character: null }),
  resetConversation: () =>
    set({
      profileId: null,
      chatSessionId: null,
      character: null,
      connectionStatus: 'idle',
      messages: [],
      errorMessage: null,
    }),
  setConnectionStatus: connectionStatus => set({ connectionStatus }),
  setConversation: (profileId, chatSessionId, character = null) =>
    set({
      profileId,
      chatSessionId,
      character,
      connectionStatus: 'idle',
      messages: [],
      errorMessage: null,
    }),
  setChatSessionId: chatSessionId => set({ chatSessionId }),
  setErrorMessage: errorMessage => set({ errorMessage }),
}));
