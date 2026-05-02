from typing import Any, Optional

class BaseAppException(Exception):
    """
    모든 커스텀 예외의 부모 클래스
    """
    def __init__(
        self,
        message: str,
        status_code: int = 500,
        error_code: str = "INTERNAL_SERVER_ERROR",
        data: Optional[dict[str, Any]] = None
    ):
        self.message = message
        self.status_code = status_code
        self.error_code = error_code
        self.data = data
        super().__init__(self.message)

class LLMException(BaseAppException):
    """
    외부 AI API (OpenAI, Gemini 등) 연동 에러
    """
    def __init__(self, message: str, data: Optional[dict[str, Any]] = None):
        super().__init__(
            message=message,
            status_code=502,
            error_code="LLM_SERVICE_ERROR",
            data=data
        )

class STTValidationException(BaseAppException):
    """
    STT 요청 오디오가 올바르지 않을 때 발생하는 예외입니다.
    """
    def __init__(self, message: str, data: Optional[dict[str, Any]] = None):
        super().__init__(
            message=message,
            status_code=400,
            error_code="STT_VALIDATION_ERROR",
            data=data
        )

class STTModelException(BaseAppException):
    """
    STT 모델 로드 또는 추론 중 문제가 생겼을 때 발생하는 예외입니다.
    """
    def __init__(self, message: str, data: Optional[dict[str, Any]] = None):
        super().__init__(
            message=message,
            status_code=502,
            error_code="STT_MODEL_ERROR",
            data=data
        )

class TTSValidationException(BaseAppException):
    """
    TTS 요청 데이터가 올바르지 않을 때 발생하는 예외입니다.
    """
    def __init__(self, message: str, data: Optional[dict[str, Any]] = None):
        super().__init__(
            message=message,
            status_code=400,
            error_code="TTS_VALIDATION_ERROR",
            data=data
        )

class TTSProviderException(BaseAppException):
    """
    Gemini TTS 호출 또는 응답 처리 중 문제가 발생했을 때 발생하는 예외입니다.
    """
    def __init__(self, message: str, data: Optional[dict[str, Any]] = None):
        super().__init__(
            message=message,
            status_code=502,
            error_code="TTS_PROVIDER_ERROR",
            data=data
        )

class VisionValidationException(BaseAppException):
    """
    이미지 객체 후보 추출 요청 데이터가 올바르지 않을 때 발생하는 예외입니다.
    """
    def __init__(self, message: str, data: Optional[dict[str, Any]] = None):
        super().__init__(
            message=message,
            status_code=400,
            error_code="VISION_VALIDATION_ERROR",
            data=data
        )

class VisionModelException(BaseAppException):
    """
    이미지 객체 후보 추출 모델 로드 또는 추론 중 문제가 생겼을 때 발생하는 예외입니다.
    """
    def __init__(self, message: str, data: Optional[dict[str, Any]] = None):
        super().__init__(
            message=message,
            status_code=502,
            error_code="VISION_MODEL_ERROR",
            data=data
        )

class ValidationException(BaseAppException):
    """
    비즈니스 로직 검증 에러
    """
    def __init__(self, message: str, data: Optional[dict[str, Any]] = None):
        super().__init__(
            message=message,
            status_code=400,
            error_code="VALIDATION_ERROR",
            data=data
        )

class NotFoundException(BaseAppException):
    """
    리소스를 찾을 수 없는 경우
    """
    def __init__(self, message: str = "Resource not found", data: Optional[dict[str, Any]] = None):
        super().__init__(
            message=message,
            status_code=404,
            error_code="NOT_FOUND",
            data=data
        )

class UnauthorizedException(BaseAppException):
    """
    인증 실패 또는 권한 없음
    """
    def __init__(self, message: str = "Unauthorized access", data: Optional[dict[str, Any]] = None):
        super().__init__(
            message=message,
            status_code=401,
            error_code="UNAUTHORIZED",
            data=data
        )
