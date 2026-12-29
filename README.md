# Hongik Book Store : 홍책방


<div align="center">

**홍익대학교 학생 전용 중고 교재 거래 및 정보 공유 플랫폼**

</div>

---

### Introduction
> 2025학년도 홍익대학교 컴퓨터공학과 졸업프로젝트 <br/>
> 프로젝트 기간: 2025.03 ~ 2025.11

이 저장소는 보관된 원본 [HongikBookStore/HongBookStore](https://github.com/HongikBookStore/HongBookStore)를 이어받아 개인적으로 고도화합니다.
원본의 커밋 히스토리와 작성자 정보는 그대로 유지합니다. 팀원별 기여는 원본 저장소의 기여자 목록에서 확인할 수 있습니다.

### Tech Stacks
> Frontend: <br/>
![TypeScript](https://img.shields.io/badge/TypeScript-3178C6?style=for-the-badge&logo=typescript&logoColor=white)
![React](https://img.shields.io/badge/react-%2320232a.svg?style=for-the-badge&logo=react&logoColor=%2361DAFB)
![Vite](https://img.shields.io/badge/vite-%23646CFF.svg?style=for-the-badge&logo=vite&logoColor=white)
![Vercel](https://img.shields.io/badge/Vercel-000000?style=for-the-badge&logo=vercel&logoColor=white)

> Backend: <br/>
![Java](https://img.shields.io/badge/java-%23ED8B00.svg?style=for-the-badge&logo=openjdk&logoColor=white)
![Spring](https://img.shields.io/badge/spring-%236DB33F.svg?style=for-the-badge&logo=spring&logoColor=white)
![Spring Security](https://img.shields.io/badge/Spring_Security-6DB33F?style=for-the-badge&logo=Spring-Security&logoColor=white)
![JWT](https://img.shields.io/badge/JWT-black?style=for-the-badge&logo=JSON%20web%20tokens)
![Python](https://img.shields.io/badge/Python-3776AB?style=for-the-badge&logo=python&logoColor=white)
![Flask](https://img.shields.io/badge/Flask-000000?style=for-the-badge&logo=flask&logoColor=white)

> DB: <br/>
![MySQL](https://img.shields.io/badge/mysql-4479A1.svg?style=for-the-badge&logo=mysql&logoColor=white)
![Redis](https://img.shields.io/badge/redis-%23DD0031.svg?style=for-the-badge&logo=redis&logoColor=white)

> Others: <br/>
![Git](https://img.shields.io/badge/git-%23F05033.svg?style=for-the-badge&logo=git&logoColor=white)
![GitHub](https://img.shields.io/badge/github-%23121011.svg?style=for-the-badge&logo=github&logoColor=white)
![Google Cloud](https://img.shields.io/badge/Google_Cloud-4285F4?style=for-the-badge&logo=google-cloud&logoColor=white)
![Docker](https://img.shields.io/badge/docker-%230db7ed.svg?style=for-the-badge&logo=docker&logoColor=white)
![GitHub Actions](https://img.shields.io/badge/GitHub_Actions-2088FF?style=for-the-badge&logo=github-actions&logoColor=white)

---

## 프로젝트 개요
HongBookStore는 **홍익대학교 학생 전용 중고 교재 거래 및 정보 공유 플랫폼**입니다.  
단일 레포지토리 안에 **백엔드(Spring Boot)**와 **프론트엔드(React + Vite)**가 함께 구성되어 있습니다.

### 핵심 기능
- 중고 교재 판매글: 검색/필터/정렬, ISBN 기반 등록/직접 등록, 이미지 업로드, 상태 변경, 찜하기, 최근 본 글
- 구해요 게시판: 글 작성/수정/삭제, 댓글/대댓글
- 실시간 채팅: STOMP WebSocket, 채팅방, 메시지, 거래 예약(요청/수락/취소/완료), SSE 알림
- 사용자/인증: OAuth2(구글/네이버/카카오), JWT, 학생 인증 메일, 프로필/이미지 변경, 계정 탈퇴
- 리뷰/후기: 장소 리뷰(이미지/리액션), 거래 상대 평가(판매자/구매자) 및 요약
- 지도/장소: 네이버 장소 검색, 좌표/주소 변환, 길찾기 프록시
- 외부 연동: Kakao Books 검색, KMA 주간 날씨, 유해 표현 필터(Toxic Filter)
- 운영 기능: 신고(Admin), 알림 스트림, Actuator 헬스체크

### 시스템 구성
- Frontend: React 19 + Vite, TypeScript, React Router, styled-components
- Backend: Spring Boot 4.2 (Java 21), Spring Security, WebSocket(STOMP), JPA, WebFlux(WebClient)
- Data: MySQL, Redis, Flyway
- Storage: 로컬 파일 시스템(`./uploads`)
- Monitoring: Spring Boot Actuator
- Deployment: Docker, GCP Cloud Run, Vercel (원본 프로젝트의 운영 구성이다. 이 저장소는 로컬에서만 실행한다)

### 프로젝트 구조
```
backend/src/main/java/com/hongik/books   # Spring Boot 백엔드
backend/src/main/resources              # application.yml, 템플릿
backend/Dockerfile                      # 백엔드 컨테이너 빌드
frontend                                # React + Vite 프론트엔드
deploy                                  # 배포 스크립트/가이드 (Cloud Run, Vercel)
```

### 환경 변수
**백엔드 (backend/.env)**  
`application.yml`이 `.env`를 자동으로 읽습니다.
```bash
# DB
MYSQL_HOST=localhost
MYSQL_PORT=3306
MYSQL_DB=hongbookstore
MYSQL_USERNAME=hongik
MYSQL_PASSWORD=secret

# Redis
REDIS_HOST=localhost
REDIS_PORT=6379

# JWT
JWT_SECRET_KEY=base64-encoded-secret

# OAuth2 (Google/Naver/Kakao)
GOOGLE_CLIENT_ID=
GOOGLE_CLIENT_SECRET=
NAVER_CLIENT_ID=
NAVER_CLIENT_SECRET=
KAKAO_CLIENT_ID=
KAKAO_CLIENT_SECRET=

# Mail (Gmail SMTP)
MAIL_USERNAME=
MAIL_PASSWORD=

# External APIs
KAKAO_API_REST_KEY=
NAVER_SEARCH_ID=
NAVER_SEARCH_SECRET=
NAVER_ROUTE_ID=
NAVER_ROUTE_SECRET=
KMA_APIHUB_KEY=

# CORS/Origin (ALLOWED_ORIGINS에 적은 주소에서만 API와 WebSocket을 쓸 수 있다. 여러 개는 쉼표로 구분)
FRONTEND_BASE_URL=http://localhost:5173
ALLOWED_ORIGINS=http://localhost:5173

# Server
PORT=8080
MANAGEMENT_PORT=8080

# Toxic Filter (옵션. 검사 서버 주소를 적은 경우에만 글과 채팅을 그 서버로 보내 검사한다)
TOXIC_FILTER_BASE_URL=
TOXIC_FILTER_API_KEY=
```

**프론트엔드 (frontend/.env)**  
```bash
VITE_API_BASE=http://localhost:8080/api
VITE_BACKEND_ORIGIN=http://localhost:8080
VITE_WS_BASE=ws://localhost:8080
VITE_NAVER_MAP_CLIENT_ID=
VITE_NAVER_MAP_CLIENT_SECRET=
```

### 로컬 실행
외부 서비스 키와 `.env` 없이 로그인, 글쓰기, 채팅을 실행할 수 있습니다. Docker, JDK 21, Node 26.15.1, pnpm 12.10.0이 필요합니다.
Node 25부터 corepack이 빠졌으므로 `npm install -g corepack`과 `corepack enable pnpm`을 먼저 실행하세요.

1. 저장소 루트에서 MySQL과 Redis를 실행합니다.
   ```bash
   docker compose up -d --wait
   ```
2. 백엔드를 `local` 프로필로 실행합니다. 테이블은 Flyway가 만듭니다.
   ```bash
   cd backend
   SPRING_PROFILES_ACTIVE=local ./gradlew bootRun
   ```
3. 새 터미널을 열어 저장소 루트에서 프론트엔드를 실행합니다.
   ```bash
   pnpm install
   pnpm dev
   ```
4. <http://localhost:5173/login>에서 `판매자로 로그인(개발용)`이나 `구매자로 로그인(개발용)`을 누릅니다. 채팅은 일반 창과 시크릿 창에서 한 명씩 로그인해 확인합니다.

- 개발용 로그인은 비밀번호를 확인하지 않습니다. 백엔드는 `local` 프로필에서만 이 API를 만들고, `prod`를 함께 켜면 만들지 않습니다.
- 소셜 로그인, 메일, 책 검색, 지도는 키가 있어야 동작합니다. 필요한 키만 `backend/.env`와 `frontend/.env`에 적으세요. 값을 비워 둔 키는 지우세요. 빈 값이 있으면 백엔드가 시작하지 못할 수 있습니다.
- `JWT_SECRET_KEY`가 없으면 백엔드를 실행할 때마다 서명 키를 새로 만듭니다. 백엔드를 다시 실행하면 다시 로그인하세요.
- 3306이나 6379 포트를 이미 쓰고 있으면 1번과 2번 명령 앞에 `MYSQL_PORT=3307 REDIS_PORT=6380`처럼 같은 값을 붙이세요.
- 백엔드가 `Found non-empty schema(s)` 오류로 시작하지 못하면 Flyway를 넣기 전에 만든 DB가 남아 있는 것입니다. 저장소 루트에서 `docker compose down -v`로 DB 데이터를 지운 뒤 1번부터 다시 실행하세요.
- 종료하려면 `docker compose down`을 실행합니다. DB 데이터까지 지우려면 `docker compose down -v`를 실행합니다.

### Docker
1. `docker build -t hongbookstore backend`
2. `docker run --env-file backend/.env -p 8080:8080 hongbookstore`

### 배포
- 백엔드: `deploy/cloudrun/README.md`
- 프론트엔드: `deploy/vercel/README.md`
- 프록시/리라이트: `frontend/vercel.json`

### 테스트/품질
- Backend 테스트: `cd backend && ./gradlew test` (Docker 필요)
- Frontend 타입 검사·린트·서식: `pnpm type-check`, `pnpm lint`, `pnpm format:check`
- Frontend 테스트: `pnpm test:unit --run`, `pnpm test:e2e`
