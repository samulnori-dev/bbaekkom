import { api, type ApiResponse } from '../api';
import type {
  ObjectCandidateCheckResult,
  ObjectCandidateRequestImage,
} from '../../types/character';

type ReactNativeFormFile = {
  uri: string;
  name: string;
  type: string;
};

export async function createObjectCandidate({
  image,
  profileId,
}: {
  image: ObjectCandidateRequestImage;
  profileId: number;
}): Promise<ObjectCandidateCheckResult> {
  const formData = new FormData();

  formData.append('image', {
    uri: image.uri,
    name: image.fileName ?? `object-candidate-${Date.now()}.jpg`,
    type: image.type ?? 'image/jpeg',
  } as ReactNativeFormFile);

  const response = await api.post<ApiResponse<ObjectCandidateCheckResult>>(
    `/profiles/${profileId}/objects/candidates`,
    formData,
    {
      headers: {
        'Content-Type': 'multipart/form-data',
      },
    },
  );

  console.log('[createObjectCandidate] response', response.data);

  return response.data.data;
}
