import { useEffect, useRef } from 'react';
import { Alert, Image, Pressable, Text, View } from 'react-native';
import { useMutation } from '@tanstack/react-query';

import { createObjectCandidate } from '../../api/character/createObjectCandidate';
import { useSelectedProfile } from '../../hooks/profile/useSelectedProfile';
import { useImageUploadModalStore } from '../../store/useImageUploadModalStore';
import { useObjectPhotoStore } from '../../store/useObjectPhotoStore';
import type { ScreenName } from '../../types/navigation';

type ObjectPhotoConfirmScreenProps = {
  navigate: (screen: ScreenName) => void;
};

function ObjectPhotoConfirmScreen({ navigate }: ObjectPhotoConfirmScreenProps) {
  const requestedImageKeyRef = useRef<string | null>(null);
  const openImageUploadModal = useImageUploadModalStore((state) => state.open);
  const candidate = useObjectPhotoStore((state) => state.candidate);
  const selectedImage = useObjectPhotoStore((state) => state.selectedImage);
  const setCandidate = useObjectPhotoStore((state) => state.setCandidate);
  const clearSelectedImage = useObjectPhotoStore(
    (state) => state.clearSelectedImage,
  );
  const { selectedProfileId } = useSelectedProfile();

  const candidateMutation = useMutation({
    mutationFn: () => {
      if (!selectedProfileId) {
        throw new Error('선택된 프로필이 없습니다.');
      }
      if (!selectedImage?.uri) {
        throw new Error('선택된 이미지가 없습니다.');
      }

      return createObjectCandidate({
        profileId: selectedProfileId,
        image: {
          uri: selectedImage.uri,
          fileName: selectedImage.fileName,
          type: selectedImage.type,
        },
      });
    },
    onError: (error) => {
      setCandidate(null);
      Alert.alert(
        '이미지 확인 실패',
        error instanceof Error
          ? error.message
          : '이미지를 확인하지 못했습니다. 다시 시도해주세요.',
      );
    },
    onSuccess: (data) => {
      setCandidate(data.candidate);
    },
  });
  const requestCandidate = candidateMutation.mutate;

  useEffect(() => {
    if (!selectedProfileId || !selectedImage?.uri) {
      return;
    }

    const imageKey = `${selectedProfileId}:${selectedImage.uri}`;
    if (requestedImageKeyRef.current === imageKey) {
      return;
    }

    requestedImageKeyRef.current = imageKey;
    requestCandidate();
  }, [requestCandidate, selectedImage?.uri, selectedProfileId]);

  const isLoading = candidateMutation.isPending;
  const displayImageUri = candidate?.previewImageUrl ?? selectedImage?.uri;
  const hasCandidate = Boolean(candidate);

  function handleConfirmPress() {
    if (!candidate) {
      return;
    }

    Alert.alert(
      '후보 확인 완료',
      `candidateId: ${candidate.candidateId}\n캐릭터 생성 API는 나중에 연결할게요.`,
    );
  }

  function handleBackHomePress() {
    clearSelectedImage();
    navigate('Home');
  }

  return (
    <View className="flex-1 bg-background-base px-4 py-8">
      <View className="mt-4 flex-1 bg-white">
        <View className="flex-1 bg-background-base p-9">
          {displayImageUri ? (
            <Image
              accessibilityRole="image"
              className="h-full w-full"
              resizeMode="contain"
              source={{ uri: displayImageUri }}
            />
          ) : (
            <View className="h-full w-full items-center justify-center">
              <Text className="font-bold text-lg text-black/50">
                선택한 사진이 없어요
              </Text>
            </View>
          )}
        </View>

        <View className="px-8 py-9">
          <Text className="text-center font-extrabold text-lg text-black">
            {isLoading
              ? '이미지에서 사물을 찾고 있어요'
              : hasCandidate
                ? '이 이미지로 친구를 만들어볼까요?'
                : '확인할 수 있는 사물을 찾지 못했어요'}
          </Text>

          {candidate ? (
            <Text className="mt-3 text-center font-bold text-sm text-black/45">
              {candidate.objectName} · 신뢰도{' '}
              {Math.round(candidate.confidence * 100)}%
            </Text>
          ) : null}

          <View className="mt-8 gap-5">
            <ConfirmActionButton
              disabled={isLoading}
              label="다시 업로드"
              onPress={openImageUploadModal}
              variant="muted"
            />
            {hasCandidate ? (
              <ConfirmActionButton
                disabled={isLoading}
                label="확정"
                onPress={handleConfirmPress}
                variant="primary"
              />
            ) : (
              <ConfirmActionButton
                disabled={isLoading}
                label={isLoading ? '확인 중...' : '홈으로'}
                onPress={handleBackHomePress}
                variant="primary"
              />
            )}
          </View>
        </View>
      </View>
    </View>
  );
}

function ConfirmActionButton({
  disabled = false,
  label,
  onPress,
  variant,
}: {
  disabled?: boolean;
  label: string;
  onPress: () => void;
  variant: 'muted' | 'primary';
}) {
  return (
    <Pressable
      accessibilityRole="button"
      accessibilityState={{ disabled }}
      disabled={disabled}
      onPress={onPress}
    >
      {({ pressed }) => (
        <View
          className={`items-center rounded-xl py-4 ${
            variant === 'primary'
              ? pressed || disabled
                ? 'bg-button-yellowPressed'
                : 'bg-primary'
              : pressed || disabled
                ? 'bg-zinc-400'
                : 'bg-zinc-300'
          }`}
        >
          <Text className="font-extrabold text-base text-black">{label}</Text>
        </View>
      )}
    </Pressable>
  );
}

export default ObjectPhotoConfirmScreen;
