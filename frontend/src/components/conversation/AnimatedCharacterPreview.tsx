import { Text, View } from 'react-native';

import CharacterArtwork from '../collection/CharacterArtwork';
import type { CharacterDetail } from '../../types/character';

type AnimatedCharacterPreviewProps = {
  character: CharacterDetail | null;
};

function AnimatedCharacterPreview({ character }: AnimatedCharacterPreviewProps) {
  return (
    <View className="rounded-2xl bg-white px-4 pb-4 pt-5">
      <View className="items-center">
        <View className="h-72 w-72 items-center justify-center overflow-hidden rounded-2xl bg-background-base">
          <CharacterArtwork
            imageUrl={character?.characterImageUrl ?? null}
            sizeClassName="h-56 w-56"
          />
        </View>

        <Text className="mt-4 text-center font-extrabold text-2xl text-black">
          {character?.characterName ?? '캐릭터'}
        </Text>
      </View>
    </View>
  );
}

export default AnimatedCharacterPreview;
