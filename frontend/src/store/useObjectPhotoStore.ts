import type { Asset } from 'react-native-image-picker';
import { create } from 'zustand';
import type { ObjectCandidate } from '../types/character';

type ObjectPhotoState = {
  candidate: ObjectCandidate | null;
  selectedImage: Asset | null;
  clearCandidate: () => void;
  clearSelectedImage: () => void;
  setCandidate: (candidate: ObjectCandidate | null) => void;
  setSelectedImage: (image: Asset) => void;
};

export const useObjectPhotoStore = create<ObjectPhotoState>((set) => ({
  candidate: null,
  selectedImage: null,
  clearCandidate: () => set({ candidate: null }),
  clearSelectedImage: () => set({ candidate: null, selectedImage: null }),
  setCandidate: (candidate) => set({ candidate }),
  setSelectedImage: (selectedImage) => set({ candidate: null, selectedImage }),
}));
