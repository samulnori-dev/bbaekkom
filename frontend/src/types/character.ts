export type CharacterSummary = {
  characterId: number;
  characterName: string;
  characterImageUrl: string | null;
};

export type CharacterDetail = CharacterSummary & {
  personalityId: number;
  objectName: string | null;
  lastChatAt: string | null;
  lastTimerMinutes: number | null;
  createdAt: string;
  updatedAt: string;
};

export type CharacterPage = {
  content: CharacterSummary[];
  pageNumber: number;
  pageSize: number;
  totalElements: number;
  totalPages: number;
  hasNext: boolean;
};

export type GetCharactersParams = {
  profileId: number;
  page?: number;
  size?: number;
};

export type GetCharacterDetailParams = {
  profileId: number;
  characterId: number;
};

export type DeleteCharacterParams = GetCharacterDetailParams;

export type DeleteCharacterResult = null;

export type ObjectCandidateBoundingBox = {
  x: number;
  y: number;
  width: number;
  height: number;
};

export type ObjectCandidate = {
  candidateId: string;
  objectName: string;
  confidence: number;
  previewImageUrl: string;
  imageWidth: number;
  imageHeight: number;
  originalImageWidth: number;
  originalImageHeight: number;
  boundingBox: ObjectCandidateBoundingBox;
  originalBoundingBox: ObjectCandidateBoundingBox;
  expiresInSeconds: number;
};

export type ObjectCandidateCheckResult = {
  profileId: number;
  candidate: ObjectCandidate | null;
};

export type ObjectCandidateRequestImage = {
  uri: string;
  fileName?: string | null;
  type?: string | null;
};

export type HiddenPrompt = {
  hiddenPromptId: number;
  prompt: string;
  createdAt: string;
  updatedAt: string;
};

export type HiddenPromptList = {
  prompts: HiddenPrompt[];
};

export type HiddenPromptPayload = {
  prompt: string;
};

export type GetHiddenPromptsParams = {
  characterId: number;
};

export type CreateHiddenPromptParams = GetHiddenPromptsParams & {
  payload: HiddenPromptPayload;
};

export type UpdateHiddenPromptParams = CreateHiddenPromptParams & {
  promptId: number;
};

export type DeleteHiddenPromptParams = GetHiddenPromptsParams & {
  promptId: number;
};

export type DeleteHiddenPromptResult = null;
