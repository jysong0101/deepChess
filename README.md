# deepChess

Stockfish의 수치 분석과 생성형 AI의 자연어 해설을 결합한 웹 기반 체스 분석 서비스입니다.

사용자는 직접 기보를 진행하거나 PGN을 불러와 각 포지션을 분석하고, Stockfish가 제시한 평가·최선 수·후보 수를 바탕으로 AI 해설을 확인할 수 있습니다. 분석한 기보는 개인 보관함에 저장하고 다시 열어볼 수 있습니다.

## 주요 기능

- 체스판에서 기보 진행 및 분기 탐색
- PGN 기보 불러오기
- Stockfish 기반 포지션 분석
  - 백 관점 평가치
  - 최선 수 및 상위 후보 수 3개
  - 탐색 노드 수와 분석 시간
- Stockfish 분석 결과를 기반으로 한 AI 포지션 해설
- 동일 분석 결과에 대한 AI 해설 캐시 및 동시 요청 중복 방지
- Google OAuth2 로그인
- 개인 기보 저장, 검색, 정렬, 제목 변경 및 삭제
- H2 인메모리 데이터베이스
- AI 요청 추적 로그(JSONL, 민감 정보 마스킹)

## 기술 스택

| 영역 | 기술 |
| --- | --- |
| Backend | Java 17, Spring Boot 4.1, Spring MVC, Spring Data JPA |
| Authentication | Spring Security OAuth2 Client, Google OAuth2 |
| Database | H2 |
| Chess engine | Stockfish, Python 3.10, python-chess |
| Engine communication | gRPC, Protocol Buffers |
| AI explanation | OpenAI Responses API, Structured Outputs |
| Frontend | HTML, CSS, JavaScript |
| Build & test | Gradle, JUnit, Node.js test runner |
| Infrastructure | Docker |

## 프로젝트 구조

```text
deepChess/
├── service-server/                  # Spring Boot 애플리케이션과 프론트엔드
│   ├── src/main/java/               # API, 서비스, 엔티티, AI Provider
│   ├── src/main/proto/              # Stockfish gRPC 인터페이스
│   ├── src/main/resources/static/   # 웹 UI
│   └── src/test/                    # Java 및 JavaScript 테스트
├── stockfish-docker/                # Stockfish Python gRPC 서버
└── .env.example                     # AI 기능 환경 변수 예시
```

## 실행 환경

- Java 17
- Docker
- Google OAuth2 Client
- OpenAI 해설을 사용할 경우 OpenAI API Key
- JavaScript 테스트를 실행할 경우 Node.js

## 실행 방법

### 1. 저장소 복제

```bash
git clone https://github.com/jysong0101/deepChess.git
cd deepChess
```

### 2. Stockfish 서버 실행

```bash
docker build -t deepchess-stockfish -f stockfish-docker/dockerfile stockfish-docker
docker run --rm -p 50051:50051 --name deepchess-stockfish deepchess-stockfish
```

Stockfish gRPC 서버는 `localhost:50051`에서 요청을 받습니다.

### 3. Google OAuth2 설정

`service-server/src/main/resources/application-oauth.yml` 파일을 생성하고 Google OAuth2 Client 정보를 설정합니다. 이 파일은 Git에서 제외되므로 실제 Client Secret을 저장소에 커밋하지 마세요.

Google Cloud Console의 승인된 리디렉션 URI에는 로컬 실행 기준으로 다음 주소를 등록합니다.

```text
http://localhost:8080/login/oauth2/code/google
```

### 4. AI 해설 설정

루트의 예시 파일을 복사합니다.

```bash
cp .env.example .env
```

API 비용 없이 기능을 확인하려면 `.env`에서 Mock Provider를 사용합니다.

```properties
DEEPCHESS_AI_ENABLED=true
DEEPCHESS_AI_PROVIDER=mock
```

실제 OpenAI 해설을 사용하려면 다음 값을 설정합니다.

```properties
DEEPCHESS_AI_ENABLED=true
DEEPCHESS_AI_PROVIDER=openai
OPENAI_API_KEY=your_api_key
```

API 키가 포함된 `.env` 파일은 커밋하지 마세요.

### 5. Spring Boot 실행

```bash
cd service-server
./gradlew bootRun
```

Windows PowerShell 또는 명령 프롬프트에서는 다음 명령을 사용합니다.

```powershell
.\gradlew.bat bootRun
```

애플리케이션 실행 후 [http://localhost:8080](http://localhost:8080)으로 접속합니다.

## 테스트

### Backend 테스트

```bash
cd service-server
./gradlew test
```

Gradle 테스트는 기본적으로 Mock AI Provider를 사용하며 AI 추적 로그를 비활성화합니다.

### Frontend JavaScript 테스트

```bash
cd service-server
node --test src/test/js/*.test.mjs
```

실제 OpenAI API를 호출하는 통합 테스트는 명시적으로 허용한 경우에만 실행하세요.

```properties
RUN_OPENAI_INTEGRATION_TEST=true
```

## AI 추적 로그

AI 추적 기능을 활성화하면 기본적으로 `logs/ai` 아래에 JSONL 로그가 생성됩니다.

```properties
DEEPCHESS_AI_TRACE_ENABLED=true
DEEPCHESS_AI_TRACE_INCLUDE_CONTENT=true
```

프롬프트 및 응답 내용이 포함될 수 있으므로 운영 환경에서는 로그 보관 정책과 접근 권한을 확인해야 합니다.

## 현재 개발 상태

현재 로컬 개발과 기능 검증을 중심으로 구성된 프로젝트입니다. H2 인메모리 데이터베이스를 사용하므로 애플리케이션을 재시작하면 저장 데이터가 초기화될 수 있습니다.
