import { useEffect, useState } from 'react';
import { Modal, Pressable, ScrollView, Text, View } from 'react-native';
import { endConversation } from '../../api/conversation/endConversation';
import { sendConversationMessage } from '../../api/conversation/sendConversationMessage';
import { subscribeConversation } from '../../api/conversation/subscribeConversation';
import {
  deleteTempWavFile,
  writeTempWavFile,
} from '../../ai/tempWavFile';
import {
  playConversationTts,
  stopConversationTts,
} from '../../ai/ttsAudioPlayback';
import AnimatedCharacterPreview from '../../components/conversation/AnimatedCharacterPreview';
import { useVADRecorder } from '../../hooks/useVADRecorder';
import { useAuthStore } from '../../store/useAuthStore';
import { useConversationStore } from '../../store/useConversationStore';
import type { ChatConversationCompletedEvent } from '../../types/conversation';
import type { ScreenName } from '../../types/navigation';
import {
  getConversationStatusText,
  getVoiceButtonText,
} from '../../utils/conversation/conversationDisplay';

type ConversationScreenProps = {
  navigate: (screen: ScreenName) => void;
};

function ConversationScreen({ navigate }: ConversationScreenProps) {
  const [isEndingConversation, setIsEndingConversation] = useState(false);
  const [isSendingVoice, setIsSendingVoice] = useState(false);
  const [isAwaitingAiResponse, setIsAwaitingAiResponse] = useState(false);
  const [isHistoryVisible, setIsHistoryVisible] = useState(false);
  const accessToken = useAuthStore((state) => state.accessToken);
  const profileId = useConversationStore((state) => state.profileId);
  const chatSessionId = useConversationStore((state) => state.chatSessionId);
  const character = useConversationStore((state) => state.character);
  const recorder = useVADRecorder();
  const connectionStatus = useConversationStore(
    (state) => state.connectionStatus,
  );
  const messages = useConversationStore((state) => state.messages);
  const errorMessage = useConversationStore((state) => state.errorMessage);
  const addConversationPair = useConversationStore(
    (state) => state.addConversationPair,
  );
  const setConnectionStatus = useConversationStore(
    (state) => state.setConnectionStatus,
  );
  const setErrorMessage = useConversationStore(
    (state) => state.setErrorMessage,
  );

  useEffect(() => {
    if (!profileId || !chatSessionId) {
      return;
    }

    setConnectionStatus('connecting');
    setErrorMessage(null);

    const subscription = subscribeConversation({
      profileId,
      chatSessionId,
      accessToken,
      onInit: () => {
        setConnectionStatus('connected');
      },
      onConversation: (event) => {
        if (event.type === 'AI_MESSAGE_FAILED') {
          setConnectionStatus('error');
          setErrorMessage(event.message);
          setIsAwaitingAiResponse(false);
          return;
        }

        const completedEvent = event as ChatConversationCompletedEvent;
        addConversationPair(completedEvent.user, completedEvent.system);
        playConversationTts(completedEvent.system.tts).catch(() => {
          setErrorMessage('음성 재생에 실패했습니다.');
        });
        setIsAwaitingAiResponse(false);
      },
      onEnd: () => {
        setConnectionStatus('disconnected');
      },
      onError: (error) => {
        setConnectionStatus('error');
        setErrorMessage(error.message);
      },
    });

    return () => {
      subscription.close();
      stopConversationTts().catch(() => undefined);
    };
  }, [
    accessToken,
    addConversationPair,
    chatSessionId,
    profileId,
    setConnectionStatus,
    setErrorMessage,
  ]);

  async function handleVoiceButtonPress() {
    if (!profileId || !chatSessionId || isSendingVoice || isEndingConversation) {
      return;
    }

    if (!recorder.isMonitoring) {
      setErrorMessage(null);
      await recorder.startMonitoring();
      return;
    }

    let tempWavPath: string | null = null;

    try {
      await recorder.stopMonitoring();

      const wavBytes = recorder.getRecordedWavBytes();
      if (wavBytes.byteLength <= 44) {
        setErrorMessage('녹음된 음성이 없습니다.');
        return;
      }

      setIsSendingVoice(true);
      tempWavPath = await writeTempWavFile(wavBytes);

      await sendConversationMessage({
        profileId,
        chatSessionId,
        audioUri: tempWavPath,
        isInterrupted: isAwaitingAiResponse,
        accessToken,
      });
      setIsAwaitingAiResponse(true);
    } catch (error) {
      setErrorMessage(
        error instanceof Error
          ? error.message
          : '음성 메시지 전송에 실패했습니다.',
      );
    } finally {
      if (tempWavPath) {
        await deleteTempWavFile(tempWavPath);
      }
      setIsSendingVoice(false);
    }
  }

  async function handleEndConversationPress() {
    if (!profileId || !chatSessionId || isEndingConversation) {
      return;
    }

    setIsEndingConversation(true);
    setErrorMessage(null);

    try {
      await endConversation({
        profileId,
        chatSessionId,
        accessToken,
      });

      if (recorder.isMonitoring) {
        recorder.stopMonitoring().catch(() => undefined);
      }

      stopConversationTts().catch(() => undefined);
      navigate('Home');
    } catch (error) {
      setErrorMessage(
        error instanceof Error
          ? error.message
          : '대화 세션 종료에 실패했습니다.',
      );
    } finally {
      setIsEndingConversation(false);
    }
  }

  return (
    <View className="flex-1 bg-background-base px-6 py-8">
      <View className="rounded-2xl bg-white px-5 py-4">
        <View className="flex-row items-start justify-between gap-3">
          <View className="flex-1">
            <Text className="font-extrabold text-2xl text-black">대화 중</Text>
            <Text className="mt-2 font-bold text-base text-black/50">
              {getConversationStatusText(connectionStatus)}
            </Text>
            <Text className="mt-1 font-bold text-sm text-black/35">
              {chatSessionId ?? '세션 없음'}
            </Text>
          </View>
          <Pressable
            accessibilityRole="button"
            className="rounded-xl bg-background-base px-4 py-3"
            onPress={() => setIsHistoryVisible(true)}
          >
            <Text className="font-extrabold text-sm text-black">기록</Text>
          </Pressable>
        </View>
      </View>

      {errorMessage ? (
        <View className="mt-4 rounded-2xl bg-white px-5 py-4">
          <Text className="font-extrabold text-base text-error">
            {errorMessage}
          </Text>
        </View>
      ) : null}

      <ScrollView
        className="mt-5 flex-1"
        contentContainerClassName="pb-6"
      >
        <AnimatedCharacterPreview character={character} />
      </ScrollView>

      {recorder.error ? (
        <Text className="mb-3 text-center font-bold text-sm text-error">
          {recorder.error}
        </Text>
      ) : null}

      {isAwaitingAiResponse ? (
        <Text className="mb-3 text-center font-bold text-sm text-black/45">
          AI 응답을 기다리고 있어요.
        </Text>
      ) : null}

      <Pressable
        accessibilityRole="button"
        className={`mb-3 rounded-2xl py-4 ${
          recorder.isMonitoring ? 'bg-error' : 'bg-primary'
        }`}
        disabled={
          !profileId || !chatSessionId || isSendingVoice || isEndingConversation
        }
        onPress={handleVoiceButtonPress}
      >
        {({ pressed }) => (
          <Text
            className={`text-center font-extrabold text-xl text-white ${
              pressed || isSendingVoice ? 'opacity-80' : 'opacity-100'
            }`}
          >
            {getVoiceButtonText(recorder.isMonitoring, isSendingVoice)}
          </Text>
        )}
      </Pressable>

      <Pressable
        accessibilityRole="button"
        className="rounded-2xl bg-black py-4"
        disabled={!profileId || !chatSessionId || isEndingConversation}
        onPress={handleEndConversationPress}
      >
        {({ pressed }) => (
          <Text
            className={`text-center font-extrabold text-xl text-white ${
              pressed || isEndingConversation ? 'opacity-80' : 'opacity-100'
            }`}
          >
            {isEndingConversation ? '대화 종료 중' : '대화 종료'}
          </Text>
        )}
      </Pressable>

      <ConversationHistoryModal
        messages={messages}
        onClose={() => setIsHistoryVisible(false)}
        visible={isHistoryVisible}
      />
    </View>
  );
}

function ConversationHistoryModal({
  messages,
  onClose,
  visible,
}: {
  messages: ReturnType<typeof useConversationStore.getState>['messages'];
  onClose: () => void;
  visible: boolean;
}) {
  return (
    <Modal animationType="fade" onRequestClose={onClose} transparent visible={visible}>
      <View className="flex-1 bg-black/45 px-5 py-10">
        <View className="flex-1 rounded-2xl bg-background-base px-4 py-4">
          <View className="mb-4 flex-row items-center justify-between">
            <Text className="font-extrabold text-2xl text-black">지난 채팅</Text>
            <Pressable
              accessibilityRole="button"
              className="rounded-xl bg-black px-4 py-2"
              onPress={onClose}
            >
              <Text className="font-extrabold text-sm text-white">닫기</Text>
            </Pressable>
          </View>

          <ScrollView contentContainerClassName="gap-3 pb-3">
            {messages.length === 0 ? (
              <View className="rounded-2xl bg-white px-5 py-8">
                <Text className="text-center font-bold text-lg text-black/45">
                  아직 대화 기록이 없어요.
                </Text>
              </View>
            ) : (
              messages.map((message) => (
                <View
                  className={`max-w-full rounded-2xl px-5 py-4 ${
                    message.senderType === 'USER'
                      ? 'self-end bg-primary'
                      : 'self-start bg-white'
                  }`}
                  key={message.messageId}
                >
                  <Text
                    className={`font-bold text-lg leading-7 ${
                      message.senderType === 'USER'
                        ? 'text-white'
                        : 'text-black'
                    }`}
                  >
                    {message.displayText ?? message.content}
                  </Text>
                  {message.senderType === 'SYSTEM' && message.emotion ? (
                    <Text className="mt-2 font-bold text-sm text-black/35">
                      {message.emotion} · {message.animation}
                    </Text>
                  ) : null}
                </View>
              ))
            )}
          </ScrollView>
        </View>
      </View>
    </Modal>
  );
}

export default ConversationScreen;
