FROM python:3.10-slim

WORKDIR /app

# 컨테이너 시간대를 24시간 형식의 시간 처리 및 파이프라인 동기화를 위해 서울로 설정
ENV TZ=Asia/Seoul
RUN ln -snf /usr/share/zoneinfo/$TZ /etc/localtime && echo $TZ > /etc/timezone

# 1. requirements 폴더 전체를 도커 내부의 requirements 폴더로 복사
COPY requirements/ requirements/

# 2. 복사된 폴더 안의 base.txt를 참조하여 패키지 설치
RUN pip install --no-cache-dir -r requirements/base.txt

# 3. 나머지 소스 코드 전체 복사
COPY . .

# 4. 실행 경로 수정: main.py가 app 폴더 안에 있으므로 'app.main:app' 으로 변경
CMD ["uvicorn", "app.main:app", "--host", "0.0.0.0", "--port", "8000", "--reload"]