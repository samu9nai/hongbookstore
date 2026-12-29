# 홍책방 구조 개요

이 문서를 읽으면 홍책방의 구성 요소와 주요 요청 흐름을 파악하고, 고칠 코드의 위치를 빠르게 찾을 수 있다.
각 흐름 끝의 "알려진 결함"은 [backlog.md](backlog.md)의 항목 ID다.

기준 커밋: `6cb28fb` (2026-10-22). 코드가 바뀌면 이 문서도 함께 고친다.

## 구성 요소

```
브라우저 (React + Vite, Vercel 배포)
  │  /api/*  → Vercel rewrite → Spring 백엔드
  │  /ws-stomp (STOMP over WebSocket), /api/notifications/stream (SSE)
  ▼
Spring Boot 백엔드 (Cloud Run, 최대 인스턴스 1개)
  ├─ MySQL       : 업무 데이터 (JPA)
  ├─ Redis       : 로그아웃한 access 토큰 블랙리스트
  ├─ 이미지 저장소 : local(./uploads). GCS 모드는 지웠다(D-R)
  ├─ toxic-filter : 유해 표현 판정 (별도 저장소, Flask + KcBERT. 개편해서 들여올 예정, D-V)
  └─ 외부 API     : Kakao 책 검색, Naver 장소·길찾기, 기상청(KMA), Gmail SMTP
```

## 백엔드 패키지

루트는 `backend/src/main/java/com/hongik/books`다.

| 패키지 | 역할 |
|---|---|
| `auth` | JWT 발급·검증 필터, 로그아웃, 탈퇴 사용자 차단 필터 |
| `security/oauth` | Google·Naver·Kakao 소셜 로그인, 인가 요청 쿠키 저장소 |
| `config` | Security·CORS·WebSocket·Redis·저장소 설정 |
| `common` | `ApiResponse`, 전역 예외 처리, 이미지 저장소 구현, 지도 API 프록시 |
| `moderation` | 필드별 검사 정책(BLOCK/WARN/OFF)과 toxic-filter 클라이언트 |
| `domain/post` | 판매글, 이미지, 찜, 최근 본 글 |
| `domain/wanted`, `domain/comment` | 구해요 게시판과 익명 댓글 |
| `domain/chat` | 채팅방, 메시지(STOMP), 거래 예약 |
| `domain/notification` | SSE 알림 구독·전송 (프로세스 메모리에 emitter 보관) |
| `domain/user`, `domain/mypage` | 회원, 재학생 메일 인증, 프로필, 탈퇴 |
| `domain/review` | 장소 리뷰, 거래 상대 평가, 평가 요약 |
| `domain/place`, `domain/location`, `domain/usercategory` | 지도 장소, 내 위치, 사용자 장소 분류 |
| `domain/book`, `domain/weather`, `domain/report` | 책 검색·카테고리, 주간 날씨, 신고 |

## 프론트엔드

루트는 `frontend/src`다. 소스는 `app`·`features`·`shared` 세 층으로 나뉜다(D-P).

| 층 | 내용 |
|---|---|
| `app/` | 진입점(`main.tsx`), 라우팅(`App.tsx`), 전역 스타일, `RequireAuth`, i18n 설정과 `locales/` |
| `features/<기능>/` | 기능별 화면과 그 기능만 쓰는 컴포넌트·컨텍스트. API 모듈은 `api/`에 둔다 |
| `shared/` | 둘 이상의 기능이 쓰는 코드. `ui`(공통 UI), `layout`(Header·Footer·SidebarMenu·WarningModal), `contexts`(인증·작성 중 상태), `api`(axios 인스턴스 `client.ts`와 공통 API), `lib`(유틸) |

기능 폴더는 `home`, `auth`, `account`, `marketplace`, `wanted`, `chat`, `map`, `chatbot` 8개다.

- 의존 방향은 `app → features → shared`다. `shared`는 `features`·`app`을, 기능끼리는 서로를 import하지 않는다.
- 같은 층(`app`, 같은 기능, `shared`) 안은 상대 경로로, 층을 넘으면 `@/` 별칭(`@/shared/ui`)으로 import한다.
- 둘 이상의 기능이 쓰게 된 코드는 `shared`로 옮긴다.
- API 호출은 모두 `shared/api/client.ts`의 `api`로 한다. `api`는 쿠키를 함께 보내고, 응답 본문을 바로 돌려준다. 로그인한 회원의 요청이 401을 받으면 토큰을 한 번 재발급하고 요청을 다시 보낸다. 재발급도 401이면 저장된 회원 정보를 지우고 로그인 화면으로 보낸다. `features`에서 `axios`나 `fetch`를 직접 쓰면 린트 오류가 난다.
- 인증 상태는 `shared/contexts/AuthContext.tsx`가 관리한다. 토큰은 HttpOnly 쿠키에 있어 스크립트가 읽을 수 없다. `localStorage`의 `user`는 회원 정보이면서 로그인했다는 표시다. 앱을 열 때 이 값이 있으면 `/api/my/profile`로 회원 정보를 다시 불러온다.
- 다국어 문구는 `app/locales/{ko,en,ja,zh}/translation.json`에 있다.
- 스타일은 styled-components를 쓴다.

## 주요 흐름

### 로그인

1. 프론트가 `/oauth2/authorization/{provider}`로 이동한다.
2. 백엔드는 인가 요청을 JSON으로 쿠키(`oauth2_auth_request`)에 저장하고 provider로 보낸다.
3. 콜백에서 `CustomOAuth2UserService`가 **이메일로** 회원을 찾거나 새로 만든다.
4. `OAuth2LoginSuccessHandler`가 access·refresh 토큰을 쿠키에 담고 `{FRONTEND_BASE_URL}/oauth/callback`으로 보낸다(D-03). 두 쿠키 모두 `HttpOnly`, `SameSite=Lax`다. `refresh_token`은 `/api/auth` 경로에만 보낸다.
5. 이후 요청은 `access_token` 쿠키로 인증한다. `JwtAuthFilter`가 매 요청마다 회원을 DB에서 읽는다. 토큰의 `type` 클레임이 `access`일 때만 인증한다. 인증이 필요한 요청에 유효한 토큰이 없으면 401을 보낸다.
6. `POST /api/auth/refresh`는 두 토큰을 새로 발급하고, 쓴 refresh 토큰을 Redis 블랙리스트에 넣는다. 같은 토큰을 다시 쓰면 401이다. 재발급할 때마다 refresh 토큰의 24시간이 다시 시작된다.
7. `POST /api/auth/logout`은 두 토큰을 블랙리스트에 넣고 쿠키를 지운다.

권한은 `USER`(가입) → `STUDENT`(홍익대 메일 인증 완료) → `ADMIN` 순이다. 글쓰기 대부분은 `STUDENT` 이상이 필요하다.

알려진 결함: SEC-08, SEC-21.

### 채팅과 거래 예약

1. 구매자가 판매글에서 채팅방을 만든다 (`POST /api/chat/rooms`).
2. 프론트는 `/ws-stomp/websocket`에 STOMP로 연결하고 `/sub/chat/room/{roomId}`를 구독한다. `StompAuthInterceptor`가 연결 요청(handshake)의 쿠키로 인증된 회원인지와 구독하는 방의 참가자인지를 검사하고, 허용한 주소 말고는 거절한다. 서버와 프론트는 10초마다 신호(heartbeat)를 주고받는다. 연결이 끊기면 프론트가 3초마다 다시 연결하고, 연결한 뒤 메시지 목록을 불러와 놓친 메시지를 채운다.
3. 메시지는 `/pub/chat.sendMessage`로 방 번호와 내용만 보낸다. 서버는 발신자를 인증 주체로, 수신자와 판매글을 채팅방 정보로 정한다. 이어서 유해 표현을 검사하고 저장한 뒤 방 구독자에게 전달하고, 수신자에게 SSE 알림을 보낸다.
4. 예약은 REST(`/api/chat/rooms/{roomId}/reservation`)로 요청 → 수락 → 완료 또는 취소한다.
5. 판매글 상태(`for_sale`, `reserved`, `sold_out`)는 **프론트가 예약 API 다음에 따로 호출해서** 바꾼다.
6. 판매글과 구해요 글을 삭제하면 `deleted_at`만 기록한다(D-16, D-17). 채팅·거래·신고 기록에서 글을 찾거나 관리자가 상세를 볼 때는 `findById`를, 그 밖에는 삭제한 글을 빼는 `findByIdAndDeletedAtIsNull`을 쓴다.

알려진 결함: TXN-01, TXN-02, TXN-03, TXN-04.

### 유해 표현 검사

1. 게시·댓글·채팅·리뷰 저장 전에 `ModerationService.checkOrThrow`가 필드별 정책을 적용한다 (`application.yml`의 `moderation.policy`).
2. `TOXIC_FILTER_BASE_URL`을 설정한 경우에만 `ToxicFilterClient`가 그 서버의 `POST /predict`를 부른다(D-08). 제한 시간은 70초다. 주소가 없으면 검사하지 않고 허용한다.
3. 호출이 실패하면 **허용**(fail-open)으로 처리한다.

알려진 결함: MOD-01 ~ MOD-05.

### 알림 (SSE)

다른 API와 같은 쿠키로 인증하고, 인증하지 못하면 401이다. 헤더와 채팅방은 `shared/api/notifications.ts`의 연결 하나를 함께 쓴다.
서버가 거절하면 `/api/my/profile`을 먼저 불러 토큰을 재발급한 뒤 다시 연결한다. 끊긴 동안 온 알림은 다시 보내지 않는다.
서버는 emitter를 메모리에 보관하므로 인스턴스가 1개라는 전제에서만 동작한다.

알려진 결함: OPS-03, SEC-21.

## 배포

원본 프로젝트의 운영 구성이다. 이 저장소는 실제 서비스를 다시 운영하지 않고 로컬에서만 실행한다(D-06).

- 백엔드: `backend/Dockerfile`로 이미지를 만들어 Cloud Run에 배포한다. 설정은 `deploy/cloudrun/`에 있다. 요청 제한 시간 60초, 최대 인스턴스 1개.
- 프론트: Vercel. `vercel.json`이 `/api/*`를 Cloud Run 주소로 rewrite한다. `api/[...path].js` 서버리스 프록시도 함께 있다.

## DB 스키마

서버가 켜질 때 Flyway가 `backend/src/main/resources/db/migration`의 SQL을 번호 순서대로 적용한다(D-12).

- 엔티티의 테이블 구조를 바꾸면 다음 번호의 파일(`V2__설명.sql`)을 추가한다. `main`에 병합한 파일은 고치지 않는다. Flyway가 내용이 바뀐 파일을 발견하면 서버가 켜지지 않는다.
- `dev`와 `local` 프로필은 `ddl-auto: validate`라서 테이블이나 컬럼 형식이 엔티티와 다르면 서버가 켜지지 않는다. 인덱스와 제약은 검사하지 않는다. 기본값은 `none`이다.
- `test` 프로필은 Flyway를 끄고 H2에 엔티티로 테이블을 만든다. 마이그레이션, 잠금, 유일성 제약은 `@MySqlTest`를 붙인 테스트로 실제 MySQL에서 확인한다.

## 로컬 실행

`compose.yaml`이 MySQL과 Redis를 띄우고, `local` 프로필이 `dev` 설정에 로컬 기본값을 더한다. 외부 키와 `.env`가 필요 없다.
`LocalLoginController`는 이 프로필에서만 테스트 회원의 로그인 API를 만든다(D-11). 토큰은 소셜 로그인과 같은 `OAuth2LoginSuccessHandler`가 넘긴다.
실행 순서는 [README](../README.md#로컬-실행)에 있다.
