import { useMutation, useQuery } from '@tanstack/react-query';
import { Pressable, Text, View } from 'react-native';
import Svg, { Circle, Path } from 'react-native-svg';

import { getRecentCharacter } from '../../api/character/getRecentCharacter';
import { startConversation } from '../../api/conversation/startConversation';
import CharacterArtwork from '../../components/collection/CharacterArtwork';
import { useSelectedProfile } from '../../hooks/profile/useSelectedProfile';
import { useConversationStore } from '../../store/useConversationStore';
import { useImageUploadModalStore } from '../../store/useImageUploadModalStore';
import type { CharacterDetail } from '../../types/character';
import type { ScreenName } from '../../types/navigation';

const DEFAULT_CONVERSATION_MINUTES = 10;

type HomeScreenProps = {
  navigate: (screen: ScreenName) => void;
};

type RecentObjectCardProps = {
  recentCharacter: CharacterDetail;
  isStartingConversation: boolean;
  onStartConversationPress: () => void;
};

type PressableButtonProps = {
  label: string;
  onPress: () => void;
  disabled?: boolean;
  variant?: 'primary' | 'secondary';
};

function HomeScreen({ navigate }: HomeScreenProps) {
  const openImageUploadModal = useImageUploadModalStore((state) => state.open);
  const setConversation = useConversationStore(
    (state) => state.setConversation,
  );
  const { selectedProfile, selectedProfileId } = useSelectedProfile();

  const recentCharacterQuery = useQuery({
    queryKey: ['recentCharacter', selectedProfileId],
    queryFn: () => getRecentCharacter(selectedProfileId as number),
    enabled: selectedProfileId !== null,
  });

  const recentCharacter = recentCharacterQuery.data ?? null;
  const requestedTimerMinutes =
    recentCharacter?.lastTimerMinutes ?? DEFAULT_CONVERSATION_MINUTES;

  const startConversationMutation = useMutation({
    mutationFn: () => {
      if (!selectedProfileId || !recentCharacter) {
        throw new Error(
          'Selected profile and recent character are required to start conversation.',
        );
      }

      return startConversation(selectedProfileId, {
        characterId: recentCharacter.characterId,
        requestedTimerMinutes,
      });
    },
    onError: (error) => {
      console.log('대화 시작 실패:', error);
    },
    onSuccess: (data) => {
      console.log('대화 시작 성공:', data.chatSessionId);
      setConversation(
        selectedProfileId as number,
        data.chatSessionId,
        recentCharacter,
      );
      navigate('Conversation');
    },
  });

  return (
    <View className="flex-1 bg-background-base px-8 pt-6">
      <ProfileChip profileName={selectedProfile?.name ?? '아이'} />

      <View className="mt-10 flex-1">
        <Text className="p-3 font-extrabold text-3xl leading-10 text-black">
          최근 대화한 캐릭터
        </Text>

        {recentCharacterQuery.isLoading ? (
          <RecentCharacterStateCard
            description="최근 대화한 친구를 확인하고 있어요."
            title="잠시만 기다려주세요"
          />
        ) : recentCharacterQuery.isError ? (
          <RecentCharacterStateCard
            description="잠시 후 다시 시도해주세요."
            title="최근 대화한 친구를 불러오지 못했어요"
          />
        ) : recentCharacter ? (
          <RecentObjectCard
            recentCharacter={recentCharacter}
            isStartingConversation={
              startConversationMutation.isPending || !selectedProfileId
            }
            onStartConversationPress={() => startConversationMutation.mutate()}
          />
        ) : (
          <EmptyFriendCard />
        )}

        <NewFriendCard onPress={openImageUploadModal} />
      </View>
    </View>
  );
}

function ProfileChip({ profileName }: { profileName: string }) {
  return (
    <View className="self-start rounded-3xl bg-white px-3 py-2">
      <View className="flex-row items-center">
        <AvatarMark />
        <Text className="ml-3 font-extrabold text-2xl text-black">
          {profileName}
        </Text>
      </View>
    </View>
  );
}

function AvatarMark() {
  return (
    <View className="h-16 w-16 overflow-hidden rounded-full bg-primary">
      <View className="absolute bottom-2 right-1 -rotate-12 flex-row items-end">
        <View className="h-7 w-7 items-center justify-end rounded-full bg-white pb-1.5">
          <View className="h-2.5 w-2.5 rounded-full bg-zinc-900" />
        </View>
        <View className="-ml-1 h-7 w-7 items-center justify-end rounded-full bg-white pb-2">
          <View className="h-2.5 w-2.5 rounded-full bg-zinc-900" />
        </View>
      </View>
    </View>
  );
}

function RecentObjectCard({
  recentCharacter,
  isStartingConversation,
  onStartConversationPress,
}: RecentObjectCardProps) {
  return (
    <View className="mt-3 rounded-2xl border-2 border-zinc-300 bg-white px-4 pb-6 pt-7">
      <View className="mb-5 items-center">
        <View className="h-48 w-48 items-center justify-center overflow-hidden rounded-3xl bg-background-base">
          <CharacterArtwork
            imageUrl={recentCharacter.characterImageUrl}
            sizeClassName="h-40 w-40"
          />
        </View>
        <Text
          className="mt-4 text-center font-extrabold text-3xl text-black"
          numberOfLines={1}
        >
          {recentCharacter.characterName}
        </Text>
        <Text
          className="mt-1 text-center font-bold text-base text-black/45"
          numberOfLines={1}
        >
          {recentCharacter.objectName
            ? `${recentCharacter.objectName} 친구`
            : '최근 대화한 친구'}
        </Text>
      </View>

      <HomeActionButton
        disabled={isStartingConversation}
        label={isStartingConversation ? '시작 중...' : '대화 가기'}
        onPress={onStartConversationPress}
        variant="secondary"
      />
    </View>
  );
}

function HomeActionButton({
  label,
  onPress,
  disabled = false,
  variant = 'secondary',
}: PressableButtonProps) {
  const isPrimary = variant === 'primary';

  return (
    <Pressable
      accessibilityRole="button"
      accessibilityState={{ disabled }}
      className={isPrimary ? '-mt-12 self-center' : 'mt-5'}
      disabled={disabled}
      onPress={onPress}
    >
      {({ pressed }) => (
        <View
          className={
            isPrimary
              ? `rounded-full px-7 py-4 shadow-sm ${
                  pressed ? 'bg-button-yellowPressed' : 'bg-secondary'
                }`
              : `rounded-2xl border-2 border-zinc-300 py-4 ${
                  pressed || disabled
                    ? 'bg-background-gray'
                    : 'bg-background-base'
                }`
          }
        >
          <Text
            className={`text-center font-extrabold ${
              isPrimary ? 'text-xl text-white' : 'text-2xl text-black'
            }`}
          >
            {label}
          </Text>
        </View>
      )}
    </Pressable>
  );
}

function RecentCharacterStateCard({
  description,
  title,
}: {
  description: string;
  title: string;
}) {
  return (
    <View className="mt-5 rounded-2xl border-2 border-zinc-300 bg-white px-5 py-8">
      <Text className="font-extrabold text-2xl leading-9 text-black">
        {title}
      </Text>
      <Text className="mt-3 font-bold text-base leading-6 text-black/45">
        {description}
      </Text>
    </View>
  );
}

function EmptyFriendCard() {
  return (
    <View className="mt-5 h-96 rounded-2xl bg-white px-5 py-8 shadow-md">
      <Text className="font-extrabold text-2xl leading-9 text-black">
        아직 친구가 없어요..
        {'\n'}물건을 찍어서 친구를 만들어
        {'\n'}보아요!
      </Text>

      <View className="flex-1 items-center justify-end pb-1">
        <Text className="font-light text-8xl leading-tight text-zinc-800">
          ?
        </Text>
        <View className="h-10 w-60 rounded-full bg-zinc-300" />
      </View>
    </View>
  );
}

function NewFriendCard({ onPress }: { onPress: () => void }) {
  return (
    <Pressable
      accessibilityRole="button"
      className="mt-12 rounded-2xl border-2 border-zinc-300 bg-white px-8 py-7"
      onPress={onPress}
    >
      {({ pressed }) => (
        <View className={pressed ? 'opacity-80' : 'opacity-100'}>
          <View className="flex-row items-center justify-between">
            <Text className="font-extrabold text-2xl leading-9 text-black">
              새 친구
              {'\n'}만들러 가기
            </Text>
            <CameraIcon />
          </View>
        </View>
      )}
    </Pressable>
  );
}

function CameraIcon() {
  return (
    <Svg width={96} height={78} viewBox="0 0 96 78" fill="none">
      <Path
        d="M29 15C31 6 38 2 47 2H56C65 2 72 7 74 16L80 17C88 18 92 23 93 31C95 41 95 53 93 63C91 72 86 76 77 76H20C11 76 6 72 4 63C2 53 2 42 4 31C6 23 11 18 20 17L29 15Z"
        fill="black"
      />
      <Circle cx={50} cy={45} r={21} fill="white" />
      <Circle cx={50} cy={45} r={12} fill="black" />
    </Svg>
  );
}

export default HomeScreen;
