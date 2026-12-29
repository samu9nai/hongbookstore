# 리팩토링 백로그

이 문서는 홍책방에서 알려진 결함과 개선 작업의 단일 목록이다. 작업을 고를 때와 새 결함을 찾았을 때 이 문서를 고친다.

- 항목의 근거는 [reviews/](reviews/)의 분석·리뷰 문서에 있다. 출처 열의 `C-`는 Claude 분석, `H-`·`T-`는 Codex 분석의 항목 번호다.
- 위치는 2026-10-22 `main`(`6cb28fb`) 기준이다. 백엔드 Java 파일은 `backend/src/main/java/com/hongik/books/` 아래 경로로, 나머지 파일은 저장소 루트 기준 경로로 적는다.
- 정책 결정이 필요한 항목은 [decisions.md](decisions.md)의 결정 ID를 함께 적었다. 결정 전에는 구현하지 않는다.

## 우선순위와 상태

| 우선순위 | 뜻 |
|---|---|
| P0 | 다른 사용자의 데이터를 읽거나 바꿀 수 있다. 재배포 전에 반드시 고친다 |
| P1 | 데이터 불일치, 인증 약점, 검사 우회. 다음 단계에서 고친다 |
| P2 | 운영 안정성, 유지보수성 |
| P3 | 정리 |

상태: `대기` → `진행`(Issue 번호) → `완료`(PR 번호). 진행 중인 항목은 한 에이전트만 맡는다. 작업은 Issue로 시작한다([CONTRIBUTING.md](../CONTRIBUTING.md)).
항목이 끝나면 [완료](#완료) 절로 옮기고 한 줄 요약과 PR 번호만 남긴다. 작업 과정과 측정값은 PR 본문과 리뷰 문서에 적는다.

## 다음 작업 순서 (제안)

1. **SEC-06, FE-05**: 토큰을 HttpOnly 쿠키로 옮기고 재발급 API를 만든다(D-03). 만료된 토큰에 401을 보내야 재발급할 수 있으므로 SEC-20을 함께 고친다. 채팅 연결의 인증이 바뀌므로 채팅 라이브러리도 이때 바꾼다. 알림 구독 코드를 함께 고치므로 FE-32를 같이 또는 바로 다음에 정리한다. 회원 ID 입력 창(FE-33)도 함께 지운다.
2. **SEC-08**: 소셜 계정을 provider와 providerId로 구분한다.
3. **TXN-01 ~ TXN-03**: 예약과 판매글 상태를 서버에서 함께 바꾼다. 동시 요청은 `@MySqlTest`로 재현한다. D-01, D-02 결정이 필요하다.
4. **UX-03, UX-04**: 접근성과 오류 화면을 고치고 알림·확인 창을 통일한다.
5. **UX-05, FE-06, FE-35**: 큰 화면을 나누면서 스타일을 Tailwind로 옮기고, 서버 데이터를 TanStack Query로 관리한다(D-13).
6. **MOD-05 → MOD-06**: 모델 평가 자료를 모으고 D-05를 정한 뒤 toxic-filter를 개편한다.
7. **FE-34**: 책 표지 보정과 ISBN 인식을 실험한다(D-15). 그 뒤에 Next.js 도입을 다시 정한다(D-14).

## 보안 (SEC)

| ID | 우선 | 상태 | 문제 | 위치 | 출처 |
|---|---|---|---|---|---|
| SEC-06 | P1 | 대기 (#110) | 로그인 성공 시 access·refresh 토큰을 URL 쿼리로 전달하고 프론트가 localStorage에 저장한다. 재발급 API가 없고, 로그아웃이 refresh 토큰을 폐기하지 않는다. HttpOnly 쿠키로 옮긴다(D-03). `client.ts`는 요청에 `Authorization` 헤더가 있을 때만 401을 로그아웃으로 처리하므로 이 조건도 함께 바꾼다([PR #128 리뷰](reviews/2026-12-29-gemini-pr128.md)) | `security/oauth/handler/OAuth2LoginSuccessHandler.java:52` | C-6, H-02 |
| SEC-08 | P1 | 대기 | 소셜 계정을 이메일만으로 합친다. provider·providerId를 저장하지 않고, Kakao의 이메일 인증 여부를 확인하지 않는다 | `security/oauth/CustomOAuth2UserService.java:66` | C-9 |
| SEC-10 | P1 | 대기 | 업로드 파일의 확장자와 Content-Type을 클라이언트 값 그대로 저장한다. GCS 구현은 #72에서 지웠다 | `common/util/LocalStorageUtil.java:38` | C-10 |
| SEC-11 | P2 | 대기 | 외부 지도 API 프록시(`/api/naver/**`, `/api/directions/**`)를 로그인 없이 호출할 수 있어 API 쿼터를 소모시킬 수 있다 | `config/SecurityConfig.java` | C-11 |
| SEC-12 | P2 | 대기 | 기본 프로필이 `dev`이고, dev 프로필은 actuator 엔드포인트를 모두 노출한다 | `backend/src/main/resources/application.yml:5`, `:234` | C |
| SEC-17 | P2 | 대기 | 구해요 댓글 응답이 작성자 `userId`를 그대로 내보낸다. 댓글 목록은 로그인 없이 조회할 수 있어 "익명N"을 사용자 ID와 연결할 수 있다. 프론트가 본인 댓글 판정에 `userId`를 쓰므로 응답 계약(예: 본인 여부 필드)과 함께 정해야 한다 | `domain/comment/service/WantedCommentService.java:73`, `domain/comment/dto/WantedCommentDto.java:36`, `frontend/src/features/wanted/WantedComments.tsx:240` | [PR #82 리뷰](reviews/2026-10-29-claude-pr82.md) (실행 확인) |
| SEC-18 | P3 | 대기 | `PUT /api/wanted/**`만 역할 규칙이 없어 `anyRequest().authenticated()`가 적용된다. `POST`·`DELETE`와 달리 학생 인증을 하지 않은 `USER` 역할도 통과한다. 서비스가 소유자 검사를 하므로 남의 글은 고칠 수 없다 | `config/SecurityConfig.java:108`, `:117` | [PR #82 리뷰](reviews/2026-10-29-claude-pr82.md) (소스 확인) |
| SEC-20 | P2 | 대기 | 토큰이 없거나 만료된 요청에 백엔드가 401이 아니라 `/login`으로 가는 302를 보낸다. 백엔드에는 `/login` 화면이 없어 따라간 요청은 500으로 끝난다. 프론트의 공통 클라이언트는 401일 때만 로그아웃하므로, 사용 중에 토큰이 만료되면 화면마다 다른 오류를 보여 준다. 완료 조건: ① `/api/**`는 인증이 없으면 401을 보낸다 ② 만료된 토큰을 보낸 화면이 로그인 화면으로 이동한다. 고친 뒤 `application.yml`의 `use-relative-redirects: false`를 지운다(PR #93). SEC-06과 함께 고친다 | `config/SecurityConfig.java`, `frontend/src/shared/api/client.ts` | #127 (실행 확인) |

## 거래 정합성 (TXN)

| ID | 우선 | 상태 | 문제 | 위치 | 출처 | 결정 |
|---|---|---|---|---|---|---|
| TXN-01 | P1 | 대기 | 예약 상태와 판매글 상태를 프론트가 두 번의 요청으로 따로 바꾼다. 수락·거절 흐름은 두 번째 요청의 실패를 무시한다 | `frontend/src/features/chat/ChatRoom.tsx:1564`, `:2387` | H-03 | |
| TXN-02 | P1 | 대기 | 화면은 판매자만 거래를 완료하게 하지만 서버는 방 참가자 누구나 허용한다 | `domain/chat/service/ChatReservationService.java:152` | H-03 | D-01 |
| TXN-03 | P1 | 대기 | 예약 요청이 호출마다 새 행을 만든다. 낙관적 잠금·유일성 제약이 없다 | `domain/chat/service/ChatReservationService.java:46`, `domain/chat/domain/ChatReservation.java` | H-03 | D-02 |
| TXN-04 | P2 | 대기 | 예약 시각의 offset을 버린다. 현재 화면은 offset 없는 값만 보내므로 잠재 결함이다 | `domain/chat/service/ChatReservationService.java:207` | H-04 | |

## 유해 표현 검사 (MOD)

MOD-03 ~ MOD-05는 지금 [toxic-filter](https://github.com/HongikBookStore/toxic-filter) 저장소에 있는 코드의 결함이다. 이 서비스는 개편해서 이 저장소로 들여온다(D-V, MOD-06).

| ID | 우선 | 상태 | 문제 | 위치 | 출처 | 결정 |
|---|---|---|---|---|---|---|
| MOD-01 | P1 | 대기 | 본문은 5,000자까지 받지만 toxic-filter는 2,000자를 넘으면 413을 돌려준다. 모델은 128토큰 뒤를 잘라 검사하지 않는다 | `domain/post/dto/SalePostCreateRequestDTO.java:27`, toxic-filter `app.py` | T-01, T-03 | |
| MOD-02 | P1 | 대기 | 검사 실패(시간 초과·인증 오류·모델 오류)를 "비속어 아님"과 같은 허용으로 처리한다. 클라이언트 제한 시간 70초가 Cloud Run 요청 제한 60초보다 길고, 채팅 전송 스레드를 막는다 | `moderation/toxic/ToxicFilterClient.java:39`, `:45` | C, T-02 | D-04 |
| MOD-03 | P1 | 대기 | 완성형 한글이 없는 입력(자모 `ㅅㅂ`, 영어)을 모델에 넣지 않고 정상으로 판정한다 | toxic-filter `app.py` 114행 부근 | C, T-03 | |
| MOD-04 | P2 | 대기 | 응답 계약: 판정값이 한국어 문자열이고, 백엔드가 기대하는 `flagged` 필드가 없다. health와 readiness가 섞여 있고 일부 잘못된 요청이 500을 돌려준다 | toxic-filter `app.py` | C, T-04, T-05 | |
| MOD-05 | P2 | 대기 | 모델 아티팩트·학습 코드·평가 결과가 없어 품질을 검증할 수 없다. 평가 자료 확보는 D-05의 입력이므로 D-05보다 먼저 한다. `gunicorn==22.0.0`의 알려진 취약점 여부를 확인해야 한다 | toxic-filter `Dockerfile`, `requirements-server.txt` | C, T-06 | |
| MOD-06 | P2 | 대기 | toxic-filter가 별도 저장소에 있다. 이 저장소의 `toxic-filter/`로 들여오되 그대로 옮기지 않고 리팩토링 목적에 맞게 개편한다. 기존 코드·모델을 일부 재사용할지 새로 만들지는 이 작업에서 정한다. MOD-03 ~ MOD-05를 함께 다룬다. 모델 유지·교체는 D-05가 정해야 한다 | `toxic-filter/` (새 경로) | D-F, D-V | D-05 |

## 프론트엔드 (FE)

| ID | 우선 | 상태 | 문제 | 위치 | 출처 |
|---|---|---|---|---|---|
| FE-02 | P2 | 대기 | `AuthProvider`가 두 번 감싸져 있다 | `frontend/src/app/main.tsx:10`, `frontend/src/app/App.tsx:88` | H-05 |
| FE-05 | P2 | 대기 | 유지보수가 끝난 `stompjs` 2.3.3을 쓴다. `@stomp/stompjs`로 바꾼다(D-13). 서버가 연결을 거절하거나 연결이 끊겨도 다시 연결하거나 알리지 않고, 전송 버튼을 눌러도 아무 일이 없다(D-M의 전송 실패 처리) | `frontend/src/features/chat/ChatRoom.tsx:21`, `:1990`, `:2185` | C |
| FE-06 | P2 | 대기 | 2,000줄이 넘는 화면 컴포넌트(PostWrite, ChatRoom)와 약 1,038 kB 메인 JS 청크. 라우트 단위 코드 분할이 없다. 화면을 나눌 때 스타일도 Tailwind로 옮긴다(D-13) | `frontend/src/features/marketplace/PostWrite.tsx`, `frontend/src/features/chat/ChatRoom.tsx`, `frontend/src/app/App.tsx` | C, H-05 |
| FE-08 | P3 | 대기 | Vite+(`vp`)로 옮길지 검토한다. 지금 쓰는 Vite·Vitest·oxlint·tsgolint가 Vite+에 들어 있어 `vp migrate`로 옮길 수 있다. oxfmt 1.0과 Vite+ 안정화 이후에 판단한다 | `frontend/` | D-H |
| FE-12 | P3 | 대기 | `getOrCreateChatRoom`이 실제 API 대신 가짜 응답(`chat_<bookId>_<시각>`)을 돌려준다. `ChatList`의 `?bookId=` 처리가 이 값으로 존재하지 않는 채팅방으로 이동한다. 지금은 이 주소를 만드는 링크가 없다 | `frontend/src/features/chat/api/chat.ts:7`, `frontend/src/features/chat/ChatList.tsx:677` | #44 |
| FE-13 | P3 | 대기 | 쓰이지 않는 코드와 어긋난 props가 남아 있다. 목록은 [FE-13 상세](#fe-13-상세)에 있다. TS 전환(FE-11)에서 동작 변경과 섞지 않으려고 그대로 옮겼다 | [FE-13 상세](#fe-13-상세) | #44, #46, #52, #60, #62, #64, #66 |
| FE-15 | P3 | 대기 | 사이드 메뉴가 현재 메뉴를 강조하지 않는다. `SubMenuButton`의 배경·글자색·테두리는 `active`를 읽지만 `SidebarMenu`는 `$active`만 넘겨서 그림자만 바뀐다 | `frontend/src/shared/layout/SidebarMenu.tsx:48` | #52 (소스 확인) |
| FE-16 | P3 | 대기 | 장소 상세에서 카테고리에 장소를 담아도 선택한 카테고리 목록이 바로 갱신되지 않는다. `PlaceDetailModal`은 선택 상자 값(문자열)을 넘기고 `Map`의 `selectedUserCategoryId`는 숫자라 `handleAddPlaceToCategory`의 비교가 항상 거짓이다. #58에서 TS로 옮기며 이 비교에 `@ts-expect-error`를 달았다 | `frontend/src/features/map/Map.tsx:562`, `frontend/src/features/map/PlaceDetailModal.tsx` | #52 (소스 확인) |
| FE-17 | P3 | 대기 | 장소 상세의 길찾기 탭이 `naver.maps.LatLngBounds`를 인자 없이 만든 뒤 `extend`한다. `@types/navermaps`는 두 꼭짓점을 요구해서 `@ts-expect-error`로 두었다. 실제 지도에서 출발지·도착지에 맞게 화면이 잡히는지 확인해야 한다. 인자 없는 생성이 실패하면 경로 그리기는 `catch`가 삼키고, 위치 맞춤은 `setTimeout` 안이라 잡히지 않은 오류가 난다 | `frontend/src/features/map/PlaceDetailModal.tsx:819`, `:898` | #52 (위험 추론) |
| FE-21 | P3 | 대기 | 사용자 프로필의 이름 찾기가 `GET /api/users/{userId}` 응답을 사용자 객체로 읽는다. 백엔드는 `ApiResponse`로 감싸 보내므로 이름을 찾지 못하고, 판매글이 있는 사용자만 판매글 목록의 `sellerNickname`으로 이름을 얻는다. 이전 화면이 이름을 넘기지 않으면 판매글이 없는 사용자는 `사용자 #<id>`로 보인다 | `frontend/src/features/account/UserProfile.tsx:144`, `domain/user/controller/UserController.java:35` | #60 (소스 확인) |
| FE-22 | P3 | 대기 | 마이페이지에서 최근 본 게시글을 누르면 "게시글로 이동할까요?" 확인 모달이 두 번 겹쳐 렌더링된다. 같은 `confirmPost` 조건의 JSX가 두 벌 있다 | `frontend/src/features/account/MyPage.tsx:1778`, `:1816` | #60 (소스 확인) |
| FE-23 | P3 | 대기 | 구해요 상세의 작성자가 항상 익명으로 보이고 조회수가 보이지 않는다. 화면은 `requesterNickname`·`views` 등을 찾지만 백엔드 `WantedDetailResponseDTO`는 `requesterId`만 보내고 이름과 조회수 필드가 없다 | `frontend/src/features/wanted/WantedDetail.tsx:738`, `:855`, `domain/wanted/dto/WantedDetailResponseDTO.java` | #62 (소스 확인) |
| FE-24 | P3 | 대기 | 책 검색 화면의 페이지 정보 초깃값이 `currentPage` 대신 `number` 키를 쓴다. 첫 응답을 받기 전이나 목록 요청이 실패하면 `currentPage`가 없어 이전·다음 버튼이 활성 상태로 보이고 눌러도 동작하지 않는다 | `frontend/src/features/marketplace/Search.tsx:251` | #64 (소스 확인) |
| FE-25 | P3 | 대기 | 나의 책방에서 판매중·예약중·판매완료 탭이 비어 있으면 상태 이름 대신 "알 수 없는 상태" 문구가 들어간다. 탭 이름(`selling` 등)으로 서버 상태 키(`FOR_SALE` 등)의 문구 표를 찾는다 | `frontend/src/features/marketplace/MyBookstore.tsx:1179` | #64 (소스 확인) |
| FE-26 | P3 | 대기 | 판매글 상세의 `SUBWAY_MAP`과 `ONCAMPUS_PLACE_LABELS`가 "생략" 주석만 있는 빈 객체다. 교외 거래역의 호선이 표시되지 않고, 교내 거래 장소는 코드(`A` 등) 그대로 보인다. 작성 화면(`PostWrite`)에는 노선 표가 있다 | `frontend/src/features/marketplace/PostDetail.tsx:762`, `:766` | #64 (소스 확인) |
| FE-27 | P3 | 대기 | 판매글 수정 화면이 책 정보와 카테고리를 제대로 불러오지 못한다. 백엔드 상세 응답에 `isbn`이 없어 항상 직접 입력 모드로 열리고, 책 제목·저자·출판사 입력 칸이 보이지만 수정 요청(`SalePostUpdateRequestDTO`)은 이 값을 보내지 않아 고쳐도 반영되지 않는다. 카테고리 값은 폼에서 빠져 선택 상자가 비어 보인다 | `frontend/src/features/marketplace/PostWrite.tsx:1860`, `domain/post/dto/SalePostUpdateRequestDTO.java` | #64 (소스 확인) |
| FE-28 | P3 | 대기 | 채팅 목록에 상대방 이름이 보이지 않고 아바타가 `?`로 나온다. `normalizeRoom`은 `buyerName`·`buyer.username` 등을 찾지만 백엔드 `ChatRoomResponse`는 `buyerNickname`·`sellerNickname`을 보낸다. 마지막 메시지·안 읽은 수도 백엔드가 보내지 않아 비어 있다 | `frontend/src/features/chat/ChatList.tsx:575`, `domain/chat/dto/ChatRoomResponse.java` | #66 (소스 확인) |
| FE-29 | P3 | 대기 | 채팅방 헤더의 상대 이름이 항상 `학생`이고, 책 제목 자리에 첫 메시지 문장이 보인다. 헤더는 서버가 보내지 않는 `messages[0].sender`로 `김학생`/`학생`을 고르고, 첫 메시지를 ` - `로 잘라 책 제목으로 쓴다. 가짜 응답을 넣은 브라우저에서 확인했다 | `frontend/src/features/chat/ChatRoom.tsx:2719` | #66 (실행 확인) |
| FE-30 | P3 | 대기 | 번역 키 비교 스크립트 `check_keys.js`가 실행되지 않는다. `frontend/package.json`이 `"type": "module"`인데 스크립트는 `require`를 써서 `node check_keys.js`가 `ReferenceError: require is not defined in ES module scope`로 끝난다. 앱이 가져오지 않는 Node 스크립트라 TS 전환과 `allowJs` 해제(#68)에서 빠졌다. 고칠지(ESM·TS로 바꾸고 `src` 밖으로 옮기기) 지울지 정해야 한다 | `frontend/src/app/locales/check_keys.js` | #68 (실행 확인) |
| FE-31 | P3 | 대기 | 채팅방이 없을 때 채팅 목록에 번역 문구 대신 키 이름 `chat.noChatRooms`·`chat.noChatRoomsDesc`가 보인다. 네 언어의 번역 파일에는 두 키가 `chat`이 아니라 `mypage` 아래에 있다. 예약 창의 중간지점 추천이 쓰는 `chat.noPathFound`는 번역 파일에 없어 알림에 키 이름이 보인다(#127, 실행 확인) | `frontend/src/features/chat/ChatList.tsx:1048`, `frontend/src/app/locales/ko/translation.json:1173` | #91 (실행 확인) |
| FE-32 | P2 | 대기 | 알림 구독의 재연결과 공유가 어긋난다. ① 토큰이 만료돼 401을 받아도 3초마다 끝없이 재시도한다. `EventSource`는 401이면 `readyState`가 2(CLOSED), 연결이 끊기면 0(CONNECTING)이라 구분할 수 있다 ② 헤더가 로그아웃 때 연결을 닫지만 `_es`를 비우지 않아, 새로고침 없이 다시 로그인하면 닫힌 연결을 돌려받아 알림이 오지 않는다 ③ 헤더와 채팅방이 연결 하나를 나눠 쓴다. 먼저 연 쪽의 처리기만 등록되고, 채팅방을 나가면 헤더의 구독도 끊긴다 | `frontend/src/shared/api/notifications.ts:85`, `:124`, `frontend/src/shared/layout/Header.tsx:1000`, `frontend/src/features/chat/ChatRoom.tsx:2158` | #99 (①의 상태값은 실행 확인, 나머지는 소스 확인) |
| FE-33 | P2 | 대기 | 구해요 글쓰기가 저장된 회원 ID와 토큰이 없으면 "테스트용 userId를 입력하세요" 창을 띄운다. 서버는 이 값을 신원으로 쓰지 않는다(SEC-02). SEC-06에서 토큰을 읽을 수 없게 되면 로그인한 회원에게도 뜰 수 있어 함께 지운다 | `frontend/src/features/wanted/WantedWrite.tsx:102`, `:831` | #112 (소스 확인) |
| FE-34 | P3 | 대기 | 판매글에 사진을 올릴 때 표지를 직접 자르고 책 정보를 손으로 입력해야 한다. OpenCV로 표지 보정과 ISBN 바코드 인식을 실험한다(D-15). 완료 조건: ① 실제 책 사진 30장으로 성공률과 처리 시간을 잰다 ② 결과를 보고 넣을지 정한다 ③ 넣는다면 글쓰기 화면에서만 불러오고, 실패하면 손으로 모서리를 맞출 수 있다. 브라우저용 OpenCV 패키지는 압축을 풀면 약 15 MB다 | `frontend/src/features/marketplace/PostWrite.tsx` | #116, D-15 |
| FE-35 | P2 | 대기 | 화면마다 로딩, 오류, 새로고침을 따로 처리한다. FE-03 뒤에 TanStack Query를 넣고 FE-06에서 나누는 화면부터 옮긴다(D-13). 옮긴 화면에서는 `react/set-state-in-effect` 무시 주석(2026-12-29 기준 26곳)도 지운다 | `frontend/src/features` | #116 (소스 확인), D-13 |
| FE-36 | P2 | 대기 | 판매글 수정 화면에서 거래 위치를 바꿔도 저장되지 않는다. 화면이 교내·교외 위치를 요청에 넣지 않고, 서버의 수정 요청 DTO에도 두 필드가 없다. 위치를 넣어 `PATCH`를 보내도 200이 오고 값은 그대로다. 완료 조건: 수정한 위치가 상세 API에 보인다 | `frontend/src/features/marketplace/PostWrite.tsx`, `domain/post/dto/SalePostUpdateRequestDTO.java` | #127 (실행 확인) |
| FE-38 | P3 | 대기 | 삭제했거나 없는 판매글의 상세 화면이 "네트워크 연결을 확인하고 다시 시도해주세요"라고 안내한다. 없는 글이라고 알리고 목록으로 가는 버튼을 보여 줘야 한다 | `frontend/src/features/marketplace/PostDetail.tsx` | #129 (실행 확인) |

### FE-13 상세

경로는 모두 `frontend/src/` 아래다. 괄호 안은 찾은 작업의 Issue 번호다.

- 쓰는 곳이 없는 모듈과 함수
  - `shared/lib/daumPostcode.ts`. #37에서 마지막 사용처가 사라졌다 (#44)
  - `shared/api/auth.ts`의 `deleteAccount`, `features/chat/api/chat.ts`의 `getOrCreateChatRoom` 외 함수 4개 (#44)
  - `shared/ui`의 `Button`·`Input`, `Form`·`CommonCard`·`Layout`의 export 대부분 (#46)
  - `features/map/PlaceTypeFilter.tsx` (#52)
- export 구조: `shared/ui/index.ts`는 `Card.tsx`의 `Card`를 이름을 붙여 내보내므로, `export *`로 다시 내보내는 `CommonCard`의 같은 이름 `Card`는 가려져 index로 가져올 수 없다. `CardHeader` 등 나머지 `CommonCard` export는 index로 가져올 수 있다. `Search`·`Wanted`는 index의 `Card`와 `CommonCard`의 `CardTitle`을 함께 쓴다 (#46)
- 컴포넌트가 읽지 않는 props: `features/map/Navermap.tsx`의 `userLocation`·`routePath`·`showMyLocation`, `features/chatbot/ChatBotContent.tsx`의 `onClose` (#52)
- 여는 코드가 없는 UI: `features/account/MyPage.tsx`의 사진 메뉴(`showPhotoMenu`)와 편집 취소 모달(`showEditCancelConfirm`) (#60)
- 늘 같은 분기로 가는 코드
  - `features/wanted/WantedWrite.tsx:748`의 `handleBookSelect`는 검색 결과의 `category`·`department`를 읽지만 `normalizeBook`이 두 값을 만들지 않아 카테고리 추론 분기가 늘 기본값으로 간다 (#62)
  - `features/wanted/WantedDetail.tsx:514`의 사이드바 처리 함수에 있는 `comments`·`detail` 메뉴는 사이드바가 보내지 않는다 (#62)
- 쓰지 않는 import와 의존성: `features/marketplace/MyBookstore.tsx:16`은 `react-qr-code`를 가져오기만 한다. TS 변환이 이 import를 번들에서 지웠으므로 import 문과 `frontend/package.json`의 의존성을 지울 수 있다 (#64)
- 라우트: `app/App.tsx:192`는 `ChatRoomWrapper`만 그린다. 래퍼는 `ChatRoom`만 그리므로 라우트에서 바로 `ChatRoom`을 써도 된다 (#66)

지금까지 지운 것(PR 번호): 쓰지 않는 `Register` 화면과 `Login`이 `Header`에 넘기던 props(#57), `Map`이 `UserCategory`에 넘기던 props(#59), `MyPage`의 정의되지 않은 `setEditResults` 호출(#61), 래퍼가 `ChatRoom`에 넘기던 props(#67).

## UI/UX (UX)

2026-12-29에 화면 12개를 가짜 API 응답으로 띄워 데스크톱(1280px)과 모바일(390px)에서 점검했다. 실제 사진, 긴 대화, 네이버 지도는 확인하지 못했다.
디자인 방향은 D-09를 따른다.

| ID | 우선 | 상태 | 문제 | 위치 | 출처 |
|---|---|---|---|---|---|
| UX-03 | P2 | 대기 | 접근성과 오류 화면이 부족하다. ① axe 검사에서 화면 12개 모두 이름 없는 버튼, 이름 없는 선택 상자, 낮은 글자 대비가 나왔다 ② 문서 언어가 `en`이다 ③ `role="dialog"`를 쓰는 모달이 없고 Escape로 닫는 코드가 없다 ④ 렌더링 오류를 잡는 `ErrorBoundary`가 없어 화면이 비어 버린다. 완료 조건: ① 화면 12개에서 axe의 WCAG A·AA 위반이 0건이다 ② 문서 언어가 선택한 언어와 같다 ③ 렌더링 오류가 나면 안내와 다시 시도할 방법을 보여 준다. 모달은 UX-04의 공용 모달에서 고친다 | `frontend/index.html:2`, `frontend/src/shared/layout/Header.tsx`, `frontend/src/app/App.tsx` | #112 (실행 확인, ③은 소스 확인) |
| UX-04 | P2 | 대기 | 알림과 확인에 브라우저 기본 창을 쓴다(`alert` 95곳, `confirm` 7곳). 완료 조건: ① 입력 오류는 입력 칸 옆에, 그 밖의 결과는 공용 알림으로 보여 준다 ② 확인 창은 공용 `Modal`을 쓰고, 초점 이동과 Escape 닫기를 지원한다 ③ `src`에 `alert`와 `confirm` 호출이 없다 | `frontend/src/shared/ui/Modal.tsx`, `frontend/src/features/chat/ChatRoom.tsx`, `frontend/src/features/marketplace/PostWrite.tsx` | #112 (소스 확인) |
| UX-05 | P2 | 대기 | 디자인 값과 부품이 화면마다 다르다. 색상 값이 241가지이고 `ModalOverlay`를 9번 따로 정의했다. 공용 `Modal`은 마이페이지만 쓴다. `--border`, `--text`, `--transition`처럼 정의하지 않은 CSS 변수도 쓴다. 완료 조건: ① 색상은 Tailwind 테마에 정의한 값만 쓴다 ② 버튼·입력·모달은 `shared/ui`의 부품을 쓴다 ③ 정의하지 않은 CSS 변수가 없다 ④ `styled-components` 의존성이 없다. FE-06과 함께 기능 폴더 단위 PR로 나누고, 시작한 폴더는 끝까지 옮긴다(D-13) | `frontend/src/app/GlobalStyles.ts`, `frontend/src/shared/ui/` | #112 (소스 확인) |
| UX-06 | P3 | 대기 | 모바일(390px) 판매글 상세에서 제목 옆 '신고하기' 버튼의 글자가 한 글자씩 세로로 꺾인다. 완료 조건: 390px에서 버튼 글자가 한 줄로 보인다 | `frontend/src/features/marketplace/PostDetail.tsx:473` | #124 (실행 확인) |
| UX-07 | P3 | 대기 | 모바일(390px) 나의 책방을 영어로 볼 때 넓은 글꼴을 쓰면 화면이 가로로 넘친다(Verdana 405px, Arial Black 399px). 기본 글꼴에서는 4개 언어 모두 넘치지 않는다. 탭 목록과 '받은 거래 후기'의 새로고침·이전·다음 버튼이 줄지 않는다. 완료 조건: 영어와 Verdana에서 문서 전체 폭이 390px다 | `frontend/src/features/marketplace/MyBookstore.tsx:131`, `:1184` | [PR #126 리뷰](reviews/2026-12-29-gemini-pr126.md) (실행 확인) |

## 백엔드·운영 (BE, OPS)

| ID | 우선 | 상태 | 문제 | 위치 | 출처 |
|---|---|---|---|---|---|
| BE-01 | P1 | 대기 | 닉네임 컬럼은 25자인데 가입 로직은 최대 50자로 만든다. 이메일 앞부분이 25자를 넘으면 가입이 실패한다 | `domain/user/domain/User.java:20`, `security/oauth/CustomOAuth2UserService.java:109` | C |
| BE-02 | P3 | 대기 | README는 JWT 비밀값을 base64라고 설명하지만 코드는 문자열의 UTF-8 바이트를 그대로 쓴다 | `auth/jwt/JwtTokenProvider.java:34`, `README.md` | C |
| BE-03 | P1 | 대기 | 판매글·찜 API의 권한 검사 테스트가 없다. 서비스 코드에는 소유자 검사가 있다. 완료 조건: ① 다른 회원이 판매글을 수정·삭제하거나 상태·이미지를 바꾸면 403이라는 테스트 ② 찜이 본인 것만 바뀐다는 테스트 ③ `ApiContractTest`에 응답 `Content-Type` 검사 추가(#78 리뷰 제안). 현재 테스트 목록은 [AGENTS.md](../AGENTS.md#검증-명령)에 있다. 다른 도메인은 BE-11, BE-12로 나눴고, 예약 로직 테스트는 TXN-01 ~ TXN-03에서 쓴다 | `domain/post/service/SalePostService.java:279`, `domain/post/service/PostLikeService.java:57` | C, H-07, [PR #78 리뷰](reviews/2026-10-22-codex-pr78.md), [PR #84 리뷰](reviews/2026-10-29-codex-pr84.md) |
| BE-04 | P3 | 대기 | 삭제한 로컬 이미지 URL을 다시 조회하면 404 대신 500을 반환한다. 포괄 예외 처리기가 `NoResourceFoundException`을 서버 오류로 바꾼다. PR #72의 기준 `11c8b6e`와 head `413fdee`에서 같은 MockMvc 검사로 재현했으며 #72의 회귀는 아니다 | `common/exception/GlobalExceptionHandler.java:115` | [PR #72 리뷰](reviews/2026-10-22-codex-pr72.md) (실행 확인) |
| BE-06 | P3 | 대기 | 예약 API가 권한 검사 실패를 403이 아니라 400으로 돌려준다. 참가자 검사(`ensureParticipant`)와 역할 검사(구매자만 요청, 판매자만 수락)가 `IllegalArgumentException`을 일으키고, `GlobalExceptionHandler`가 이를 400으로 바꾼다. 클라이언트가 권한 거절과 잘못된 입력을 구분할 수 없다. `SecurityException`으로 바꾸면 응답 문구가 "권한이 없습니다." 하나로 바뀌므로, 화면이 서버 문구를 그대로 보여 주는지 함께 확인해야 한다 | `domain/chat/service/ChatReservationService.java:52`, `:92`, `:183`, `common/exception/GlobalExceptionHandler.java:50` | #83 (소스 확인) |
| BE-07 | P3 | 대기 | 구해요 답글 작성이 부모 댓글이 같은 글에 속하는지, 글이 있는지 확인하지 않는다. 원댓글 작성도 글이 있는지 확인하지 않는다 | `domain/comment/service/WantedCommentService.java:93`, `:145` | [PR #82 리뷰](reviews/2026-10-29-claude-pr82.md) (소스 확인) |
| BE-08 | P3 | 대기 | 쓰지 않는 코드와 낡은 주석. `WantedCommentService`의 `parseJwt()`·`JwtPayload`는 서명 검증 없이 JWT 페이로드를 디코딩한다(보안 불변식 3). 호출하는 곳은 없다. 같은 클래스의 `toxicFilterClient` 필드도 쓰지 않는다. CORS 설정 주석이 이제 쓰지 않는 `X-USER-ID` 헤더를 언급한다 | `domain/comment/service/WantedCommentService.java:35`, `:236`, `config/SecurityConfig.java:149` | [PR #82 리뷰](reviews/2026-10-29-claude-pr82.md) (소스 확인) |
| BE-09 | P3 | 대기 | 구해요 글에 처음 댓글을 다는 사용자는 작성 응답의 `authorNickname`이 "익명"인데, 목록에서는 같은 댓글이 "익명2"처럼 번호를 받는다. 별칭을 저장하기 전에 계산해서 새 작성자의 번호를 찾지 못한다 | `domain/comment/service/WantedCommentService.java:220` | [PR #82 리뷰](reviews/2026-10-29-claude-pr82.md) (실행 확인) |
| BE-10 | P3 | 대기 | `GET /api/posts`를 `sort` 없이 부르면 500이다. 기본 정렬 `@PageableDefault(sort = "createdAt,desc")`를 Spring이 `createdAt,desc`라는 필드 이름으로 읽는다. 목록·검색 화면은 `sort`를 보내 영향이 없다. 판매글 상세의 '판매자의 다른 책'은 `/api/posts/seller/{sellerId}`가 실패했을 때만 이 주소를 `sort` 없이 부른다. 검색 조건에 `sellerId`가 없으므로 정렬만 고치면 그때 다른 판매자의 글이 섞인다 | `domain/post/controller/SalePostController.java:41`, `frontend/src/features/marketplace/PostDetail.tsx:945` | #104 (500은 실행 확인, 화면은 소스 확인) |
| BE-11 | P2 | 대기 | 후기 API의 권한 검사 테스트가 없다(BE-03에서 나눔). 완료 조건: ① 다른 회원의 장소 후기를 지울 수 없다는 테스트 ② 거래 당사자만 상대를 평가할 수 있다는 테스트. 403을 확인하려면 BE-13을 먼저 고친다 | `domain/review/place/service/PlaceReviewService.java:106`, `domain/review/peer/service/PeerReviewService.java:48` | H-07 (소스 확인) |
| BE-12 | P2 | 대기 | 내 위치·사용자 장소 분류·신고 API의 권한 검사 테스트가 없다(BE-03에서 나눔). 완료 조건: ① 다른 회원의 위치와 장소 분류를 조회·수정·삭제할 수 없다는 테스트 ② 신고 조회는 관리자만 할 수 있다는 테스트. 신고 삭제는 `SecurityConfig`에 규칙만 있고 API가 없다. 403·404를 확인하려면 BE-13을 먼저 고친다 | `domain/location/service/MyLocationService.java:63`, `domain/usercategory/service/UserCategoryService.java:43`, `config/SecurityConfig.java` | H-07 (소스 확인) |
| BE-13 | P2 | 대기 | 서비스가 `ResponseStatusException`으로 알린 404·403이 500으로 나간다. 포괄 예외 처리기가 모두 서버 오류로 바꾼다. 없는 장소 분류와 없는 장소 후기를 삭제하는 요청에서 500을 확인했다. 원인이 BE-04와 같아 함께 고칠 수 있다 | `common/exception/GlobalExceptionHandler.java:127`, `domain/usercategory/service/UserCategoryService.java:57`, `domain/review/place/service/PlaceReviewService.java:108`, `domain/report/service/ReportService.java:97` | #109 (404는 실행 확인, 403은 소스 확인) |
| BE-14 | P3 | 대기 | 외부 API 호출에 `RestTemplate`(4개 클래스)과 `WebClient`(2개 클래스)를 섞어 쓴다. `RestClient`로 통일하고, 필요 없어진 WebFlux 의존성을 지운다(D-12). Spring Framework 7.1이 `RestTemplate`을 제거 예정으로 표시해 컴파일 경고가 나온다(PR #93) | `common/controller/NaverApiController.java`, `common/controller/DirectionController.java`, `domain/weather/kma/KmaClient.java`, `domain/place/service/PlaceService.java`, `domain/book/client/KakaoBookApiClient.java`, `moderation/toxic/ToxicFilterClient.java` | #116 (소스 확인), D-12 |
| BE-17 | P2 | 대기 | 신고된 구해요 글을 작성자가 삭제하면 400으로 실패한다. `report`가 외래키로 참조한다. BE-16과 원인이 같다. 판매글처럼 숨길지 정하고 고친다 | `domain/wanted/service/WantedService.java:196` | #129 (실행 확인) |
| BE-18 | P3 | 대기 | 신고된 판매글을 판매자가 삭제하면 관리자가 신고 목록에서 그 글을 열 수 없다. 글은 DB에 남지만 상세 API가 삭제한 글을 모두에게 숨기고, 사진 파일은 지운다. 관리자에게 보여 줄지, 신고된 글의 사진을 남길지 정해야 한다 | `domain/post/service/SalePostService.java`, `frontend/src/features/account/AdminReportCard.tsx:240` | #129 (소스 확인) |
| OPS-02 | P2 | 대기 | DB 트랜잭션 안에서 외부 저장소에 업로드하고, 커밋 전에 알림을 보낸다 | `domain/post/service/SalePostService.java:41`, `:332`, `domain/chat/service/ChatReservationService.java` | H-06 |
| OPS-03 | P2 | 대기 | STOMP simple broker와 SSE emitter가 프로세스 메모리에 있어 인스턴스 1개에서만 동작한다. 이 전제를 문서와 설정에 명시해야 한다 | `config/WebSocketConfig.java`, `domain/notification/sse/EmitterRepository.java` | H-06 |
| OPS-05 | P2 | 대기 | WebClient 하나를 위해 webflux 전체를 쓴다. Boot 4.1에서 `spring-boot-starter-webclient`를 더했지만 webflux도 남아 있다(#78). macOS 전용 netty 의존성이 운영 빌드에 들어간다. `RestTemplate`에 제한 시간이 없다 | `backend/build.gradle.kts:36`, `:39`, `config/RestTemplateConfig.java` | C |
| OPS-06 | P3 | 대기 | Vercel `rewrite`와 서버리스 프록시가 함께 있고, 프록시가 보내는 `x-edge-key`를 백엔드가 검증하지 않는다. Cloud Run 주소가 하드코딩돼 있다 | `frontend/vercel.json`, `frontend/api/[...path].js`, `backend/src/main/resources/application.yml:190` | C |
| OPS-07 | P3 | 대기 | 코드 위생: `DepartmentNormalizer` 중복, `weather/utill` 오타, `catch (Exception …)` 43곳(2026-10-22), 작업 지시용 주석 | 여러 곳 | C |
| OPS-11 | P3 | 대기 | Boot 4.1 전환(#78)에서 동작에 필요한 것만 고치고 남긴 정리 작업이다. ① Jackson 2 databind를 직접 쓰는 4개 파일(`WantedCommentService`·`KmaClient`·`PlaceService`는 `new ObjectMapper()`를 만들고, `WeatherService`는 `KmaClient`가 돌려준 Jackson 2 `JsonNode`를 읽는다)과 Boot 4가 쓰지 않는 Jackson 2 모듈 의존성(`jackson-module-parameter-names`, `jackson-datatype-jsr310`) ② 4.1에서 새로 생긴 deprecated 경고: `ValueOperations.set(K,V,long,TimeUnit)`, Hibernate `@Check` ③ 테스트 로그의 `Serializing PageImpl instances as-is is not supported` 경고. `Page`를 그대로 응답하는 API(`/api/wanted` 등)의 JSON 계약을 정해야 한다 | `backend/build.gradle.kts`, `auth/jwt/JwtTokenRedisRepository.java:22`, `domain/post/domain/SalePost.java:26`, `domain/wanted/controller/WantedController.java:19` | #78 (실행 확인), [PR #78 리뷰](reviews/2026-10-22-codex-pr78.md) |

## 문서 (DOC)

| ID | 우선 | 상태 | 문제 | 위치 | 출처 |
|---|---|---|---|---|---|
| DOC-01 | P3 | 대기 | 영역별 개발 컨벤션 문서가 없다. NA-WA의 프론트엔드·백엔드 컨벤션은 Vue·MyBatis 기준이라 React·Spring Data JPA에 맞게 다시 써야 한다. TS 전환(FE-11)이 끝났으므로 실제 코드를 보고 쓴다 | `frontend/docs/`, `backend/docs/` | #11 |

## 완료

끝난 항목의 요약이다. 작업 과정과 측정값은 PR과 근거 문서에 있다.

| ID | PR | 요약 | 근거 |
|---|---|---|---|
| SEC-01 | #90 | `PUT`·`DELETE /api/users/{userId}`와 미사용 `deleteUser`를 제거하고(D-07), `GET /api/users/{userId}` 응답에서 `email`·`univEmail`을 뺐다 | C-1, `UserApiAccessTest` (#89) |
| SEC-02 | #82 | 구해요 글·댓글 API가 작성자를 요청 헤더 대신 `@AuthenticationPrincipal LoginUserDTO`로 정한다. 다른 사용자의 수정·삭제는 403이다 | C-2, `WantedOwnershipTest` (#81) |
| SEC-03 | #100 | 알림 구독(SSE)이 `JwtAuthFilter`의 서명·만료·로그아웃·탈퇴 검사를 거친다. 인증하지 못하면 401이고 구독을 등록하지 않는다 | C-3, `NotificationStreamAuthTest` (#99) |
| SEC-04 | #84, #102 | 채팅 REST API(#84)와 STOMP(#102)가 방 참가자를 확인한다. STOMP는 연결할 때 JWT를 검사하고, 발신자·수신자·판매글을 서버가 정한다. 허용한 주소만 구독·전송할 수 있다 | C-4, H-01, `ChatRoomAccessTest`, `ChatStompAccessTest` (#101) |
| SEC-05 | #105 | OAuth 인가 요청 쿠키를 Java 역직렬화하지 않고 정해진 필드의 JSON으로 읽는다. 읽을 수 없는 쿠키는 로그인 실패로 처리한다 | C-5, `OAuth2LoginCookieTest` (#103) |
| SEC-07 | #111 | 토큰에 `type` 클레임을 넣어 REST API·알림 구독·실시간 채팅 연결·로그아웃이 access 토큰만 받는다. 재발급 API는 SEC-06에서 만든다 | C-7, H-02, `AccessTokenTypeTest` (#109) |
| SEC-09 | #106 | CORS와 WebSocket이 `ALLOWED_ORIGINS`에 적은 출처만 허용한다. `https://*.vercel.app` 고정값을 지웠다 | C-8, `AllowedOriginsTest` (#104) |
| SEC-13 | #25 | 프론트 직접 의존성의 공개 취약점 49건을 패키지 제거(#23)와 Renovate 보안 PR로 고쳤다 | Renovate OSV 조회(#15) |
| SEC-14 | #27 | 전이 의존성의 공개 취약점 26건을 lockfile 갱신만으로 고쳤다. `pnpm audit` 0건 | `pnpm audit` (#24) |
| SEC-15 | #78 | 백엔드 런타임 의존성의 공개 취약점. 집계 기준은 Gradle `runtimeClasspath`에서 고른 아티팩트의 고유 모듈(BOM 제외)이고, 측정 스크립트는 PR #72 리뷰에 있다. Boot 3.5.10의 모듈 129개, 고유 권고 113건(critical 11)이 Boot 4.1.1과 같은 minor 패치 덮어쓰기 뒤 0건이 됐다(D-R, D-U) | [PR #72 리뷰](reviews/2026-10-22-codex-pr72.md#로컬-자동-검사), OSV querybatch (#71, #77) |
| SEC-16 | #74 | Node.js 24.21.0이 2026-10-21 보안 릴리스의 CVE 8건에 해당해 26.12.1로 올렸다(D-S) | nodejs.org 보안 릴리스 공지 (#73) |
| SEC-19 | #92 | 전이 의존성(`react-router`, `follow-redirects`, `undici`, `parse5`)의 공개 취약점 12건을 lockfile 갱신만으로 고쳤다. `pnpm audit` 0건 | `pnpm audit` (#91) |
| MOD-07 | #119 | 검사 서버 주소(`TOXIC_FILTER_BASE_URL`)를 설정한 경우에만 유해 표현을 검사한다(D-08). 원본 프로젝트의 서버 주소를 지우고 `TOXIC_FILTER_API_KEY`를 연결했다 | `ToxicFilterOptInTest` (#118) |
| FE-01 | #37 | 닫힌 장소 상세 모달을 다시 열면 나던 "Rendered more hooks" 오류를 고치고 재현 테스트를 더했다 | H-05 |
| FE-03 | #128 | 화면의 API 호출을 모두 공통 클라이언트로 옮겼다. 401 처리는 `client.ts` 한 곳에서 한다. 린트가 `features`의 `axios`·`fetch` 직접 호출을 막는다. `localStorage`의 access 토큰 읽기는 20곳 남았고 SEC-06에서 없앤다 | C, H-05, `api-auth.spec.ts` (#127) |
| FE-04 | #23 | 쓰지 않는 의존성 6개(`next-auth` 등)를 지웠다 | C, H-05 |
| FE-07 | #33 | CRA 잔재 파일과 `web-vitals` 의존성을 지웠다 | C, H-07 |
| FE-09 | #29 | `i18next` 26·`react-i18next` 17로 올려 TypeScript 7과의 peer 충돌을 없앴다 | D-H |
| FE-10 | #43 | 구해요 글 삭제가 확인 모달을 거치게 했다. 나타나지 않던 채팅 재전송 UI를 지웠다(D-M) | #37 |
| FE-11 | #45, #47, #53, #57, #59, #61, #63, #65, #67, #69 | 프론트엔드 앱 소스를 5단계로 TypeScript로 옮기고 `allowJs`를 껐다(D-N) | D-N |
| FE-14 | #49 | 브라우저 탭·manifest 아이콘을 확정한 브랜드 아이콘으로 바꿨다(D-O) | #48 |
| FE-18 | #53 | `MapPlace`의 `category`·`description` 타입에 null을 더했다 | [PR #53 리뷰](reviews/2026-10-09-codex-pr51-pr53.md) (소스·타입 검사 확인) |
| FE-19 | #55 | 프론트엔드 `src`를 `app`·`features`·`shared` 세 층으로 옮겼다(D-P) | 사용자 요청 |
| FE-20 | #55 | auth 화면이 `app/i18n`을 가져와 D-P의 의존 방향을 어기던 import를 지웠다 | [PR #55 리뷰](reviews/2026-10-10-codex-pr55.md) (소스 확인) |
| UX-01 | #126 | 768px 이하에서 사이드 메뉴를 본문 위의 2×2 메뉴로 옮겼다. 390px에서 다섯 화면의 본문 폭이 158px에서 390px로 늘었다. 다섯 화면이 따로 정의하던 `PageWrapper`를 `SidebarMenu.tsx`로 모았다 | `e2e/mobile-layout.spec.ts` (#124) |
| UX-02 | #126 | 판매글 상세와 판매자의 다른 책 목록에서 할인율로 계산한 등급을 지웠다. 판매자가 고른 필기·찢김·물 얼룩 상태와 가격 할인율은 그대로 보여 준다(D-10) | `e2e/post-detail.spec.ts` (#125) |
| BE-05 | #78 | 인증 거절 테스트의 `Location` 단언이 다른 경로·origin도 통과시키던 문제를 두 표기만 정확히 허용하도록 고쳤다 | [PR #78 리뷰](reviews/2026-10-22-codex-pr78.md) (실행 확인) |
| BE-15 | #123 | 판매글 본문과 채팅 메시지의 컬럼을 `tinytext`에서 `text`로 늘렸다(`V2`). 한글 86자부터 실패하던 본문을 입력 제한 5,000자까지 저장한다. 중복이 아닌 저장 오류를 "이미 사용 중인 값"으로 안내하지 않는다 | `TextLengthTest` (#122) |
| BE-16 | #130 | 찜·조회 기록·채팅방·신고가 있는 판매글도 삭제할 수 있다. 행을 지우지 않고 `deleted_at`을 기록해 숨긴다(`V3`, D-16). 사진 파일은 DB에 저장한 뒤에 지운다 | `SalePostDeleteTest`, 브라우저 확인 (#129) |
| OPS-04 | #14 | 활성 CI를 만들었다 | C, H-07 |
| OPS-08 | #78 | OSS 지원이 끝난 Spring Boot 3.5.10을 4.1.1로 올렸다(D-U) | api.spring.io |
| OPS-09 | #51 | Husky가 Git LFS push 훅을 가리던 문제를 `.husky/pre-push`로 고쳤다 | #48, PR #49 (실행 확인) |
| OPS-10 | #72 | 이미지 저장소의 `gcp` 모드와 `spring-cloud-gcp` 의존성을 지웠다(D-R) | OSV querybatch (#71) |
| OPS-12 | #115 | `compose.yaml`과 `local` 프로필로 외부 키와 `.env` 없이 로그인, 글쓰기, 채팅을 로컬에서 실행한다. 개발용 로그인은 `local`에서만 켜진다(D-11) | `LocalLoginTest`, `LocalLoginProfileTest`, 브라우저 확인 (#114) |
| OPS-01 | #121 | Flyway가 빈 MySQL에 전체 테이블(23개)을 만든다. `dev`와 `local`은 `ddl-auto: validate`로 실행한다(D-12) | C, H-06, `FlywayMigrationTest` (#120) |
| OPS-13 | #121 | `@MySqlTest`를 붙인 테스트는 Testcontainers의 MySQL 8.4에서 실행한다. 마이그레이션과 엔티티가 맞는지, 유일성 제약이 동시 요청을 막는지 확인한다(D-12) | `FlywayMigrationTest` (#120) |
| OPS-14 | #93 | Spring Boot를 4.1.1에서 4.2.1로 올렸다. Tomcat·Jackson 버전 고정은 Boot가 더 높은 버전을 관리해 지웠다. 리다이렉트가 상대 주소로 바뀌면 인증 실패가 200으로 보여 기존 동작을 설정으로 유지했다 | Boot 4.1.1과 4.2.1의 응답 비교 (실행 확인) |
| DOC-02 | #72 | PR #72의 의존성 수 집계 오류(212→120개)를 실제 고유 모듈 기준(218→129개)으로 바로잡았다 | [PR #72 리뷰](reviews/2026-10-22-codex-pr72.md) (실행 확인) |
