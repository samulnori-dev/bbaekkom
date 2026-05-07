"""
언어 발달 지표 분석 모듈.

현재 구현:
  - MLU-m (형태소 단위 평균 발화 길이) - Rule-based
  - 문장 완성도 % (Rule-based Kiwi + LLM 교차 검증)
  - 맥락 이해도 (context_understanding_score) - LLM
  - 발달 요약 (development_summary) - LLM
"""

import asyncio
import logging

from kiwipiepy import Kiwi
from openai import AsyncOpenAI
from pydantic import BaseModel, field_validator

from app.core.config import settings
from app.core.exceptions import LLMException
from app.domains.report_service.prompts import DEVELOPMENT_ANALYSIS_PROMPT

logger = logging.getLogger(__name__)

_kiwi = Kiwi()
_MLU_CAP: float = 10.0
_CROSS_VALIDATION_THRESHOLD: float = 30.0
# SF: 마침표/물음표/느낌표, SP: 쉼표/콜론, SS: 따옴표/괄호, SE: 줄임표, SO: 붙임표, SW: 기타 기호
_PUNCTUATION_TAGS: frozenset[str] = frozenset({"SF", "SP", "SS", "SE", "SO", "SW"})

_client = AsyncOpenAI(
    api_key=settings.gms_key,
    base_url=settings.gms_base_url,
)


class _DevelopmentLLMResponse(BaseModel):
    sentence_completeness_pct: float
    context_understanding_score: float
    development_summary: str

    @field_validator("sentence_completeness_pct")
    @classmethod
    def check_sentence_completeness_range(cls, v: float) -> float:
        if not (0.0 <= v <= 100.0):
            raise ValueError(f"sentence_completeness_pct 범위 초과: {v}")
        return v

    @field_validator("context_understanding_score")
    @classmethod
    def check_context_understanding_range(cls, v: float) -> float:
        if not (0.0 <= v <= 5.0):
            raise ValueError(f"context_understanding_score 범위 초과: {v}")
        return v


class DevelopmentStatusResult(BaseModel):
    mlu_score: float
    sentence_completeness_pct: float
    context_understanding_score: float
    development_summary: str

def _extract_utterances(conversation: list[dict]) -> list[str]:
    return [turn["message"] for turn in conversation if turn["role"] == "child"]


def _format_conversation(conversation: list[dict]) -> str:
    lines = []
    for turn in conversation:
        role = "아이" if turn["role"] == "child" else "AI"
        lines.append(f"{role}: {turn['message']}")
    return "\n".join(lines)


def _compute_rule_metrics(utterances: list[str]) -> tuple[float, float]:
    """
    MLU-m과 Rule 기반 문장 완성도를 하나의 tokenize 루프에서 계산합니다.
    run_in_executor로 스레드풀에서 실행되는 동기 함수입니다.

    유효 발화 기준: 공백 제거 후 길이 2 이상.

    Returns:
        (mlu_score, rule_sentence_completeness_pct) 튜플.
    """
    valid = [u for u in utterances if u and len(u.strip()) >= 2]
    if not valid:
        return 0.0, 0.0

    total_morphemes = 0
    predicate_count = 0
    for utt in valid:
        tokens = _kiwi.tokenize(utt)
        content_tokens = [t for t in tokens if t.tag not in _PUNCTUATION_TAGS]
        total_morphemes += len(content_tokens)
        if any(t.tag.startswith("V") for t in content_tokens):
            predicate_count += 1

    mlu = round(min(total_morphemes / len(valid), _MLU_CAP), 1)
    rule_pct = (predicate_count / len(valid)) * 100
    return mlu, rule_pct


async def _call_development_llm(conversation: list[dict]) -> _DevelopmentLLMResponse:
    """
    전체 대화를 단일 LLM 호출로 평가합니다.

    Returns:
        _DevelopmentLLMResponse

    Raises:
        LLMException: LLM 호출 또는 파싱 실패 시.
        ValueError: 반환값이 유효 범위를 벗어날 시.
    """
    conversation_text = _format_conversation(conversation)
    prompt = DEVELOPMENT_ANALYSIS_PROMPT.format(conversation_text=conversation_text)

    try:
        response = await _client.chat.completions.create(
            model=settings.gms_model,
            messages=[{"role": "user", "content": prompt}],
            max_completion_tokens=3000,
            response_format={"type": "json_object"},
        )
        content = response.choices[0].message.content or ""
        content = content.strip()

        try:
            parsed = _DevelopmentLLMResponse.model_validate_json(content)
        except Exception:
            logger.error(f"Development LLM parse error | raw: {content[:200]}")
            raise LLMException(
                message="언어 발달 LLM 응답 파싱 실패.",
                data={"raw": content[:200]},
            )
        return parsed

    except (LLMException, ValueError):
        raise
    except Exception as e:
        logger.exception(f"Development LLM error: {e}")
        raise LLMException(
            message="언어 발달 LLM 호출 중 오류가 발생했습니다.",
            data={"detail": str(e)},
        )


def _apply_cross_validation_and_weight(rule_pct: float, llm_pct: float) -> float:
    """가중 평균으로 최종 문장 완성도를 산출합니다."""
    final = rule_pct * 0.4 + llm_pct * 0.6
    return min(round(final, 1), 100.0)


async def analyze_development_status(conversation: list[dict]) -> DevelopmentStatusResult:
    """
    전체 대화를 분석하여 언어 발달 지표를 반환합니다.

    Rule(Kiwi) + LLM 교차 검증으로 문장 완성도를 산출하고,
    맥락 이해도와 발달 요약은 LLM 단일 호출로 획득합니다.

    Args:
        conversation: 전체 대화 [{"role": "child"|"ai", "message": str}, ...]

    Returns:
        DevelopmentStatusResult
    """
    utterances = _extract_utterances(conversation)
    loop = asyncio.get_running_loop()

    rule_result, llm_result = await asyncio.gather(
        loop.run_in_executor(None, _compute_rule_metrics, utterances),
        _call_development_llm(conversation),
        return_exceptions=True,
    )

    if isinstance(rule_result, BaseException):
        raise rule_result

    mlu, rule_pct = rule_result

    if isinstance(llm_result, BaseException):
        raw = getattr(llm_result, "data", {}).get("raw", "") if hasattr(llm_result, "data") else ""
        logger.warning(f"언어 발달 LLM 호출 실패: {llm_result} | raw: {raw!r}")
        raise llm_result

    llm_pct = llm_result.sentence_completeness_pct

    if abs(rule_pct - llm_pct) >= _CROSS_VALIDATION_THRESHOLD:
        logger.warning(
            f"문장 완성도 교차 검증 차이 큼 (rule={rule_pct:.1f}, llm={llm_pct:.1f}), LLM 재호출"
        )
        try:
            llm_retry = await _call_development_llm(conversation)
            llm_pct_retry = llm_retry.sentence_completeness_pct
            if abs(rule_pct - llm_pct_retry) >= _CROSS_VALIDATION_THRESHOLD:
                logger.warning(
                    f"재호출 후에도 차이 큼 (rule={rule_pct:.1f}, llm={llm_pct_retry:.1f}), rule 우선 적용"
                )
                llm_pct = rule_pct
            else:
                llm_pct = llm_pct_retry
                llm_result = llm_retry
        except (LLMException, ValueError):
            logger.warning("재호출 실패, rule 우선 적용")
            llm_pct = rule_pct

    sentence_completeness_pct = _apply_cross_validation_and_weight(rule_pct, llm_pct)
    context_understanding_score = round(llm_result.context_understanding_score, 1)

    return DevelopmentStatusResult(
        mlu_score=mlu,
        sentence_completeness_pct=sentence_completeness_pct,
        context_understanding_score=context_understanding_score,
        development_summary=llm_result.development_summary,
    )