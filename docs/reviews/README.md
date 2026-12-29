# 분석·리뷰 문서 목차

이 목차를 보면 리뷰 문서마다 무엇을 검토했고, 어떤 판정을 내렸고, 어떤 백로그 항목으로 이어졌는지 파일을 열지 않고 찾을 수 있다.

- 리뷰 문서는 작성 당시의 기록이다. 나중에 규칙이나 코드가 바뀌어도 본문을 고치지 않는다. 현재 규칙은 [AGENTS.md](../../AGENTS.md)와 [decisions.md](../decisions.md)가 정본이다.
- 새 리뷰 문서를 추가하면 이 표에 한 줄을 더한다. 파일 이름과 본문 형식은 [AGENTS.md의 에이전트 협업](../../AGENTS.md#에이전트-협업)을 따른다.
- "이어진 항목"은 그 리뷰가 [backlog.md](../backlog.md)에 새로 더한 항목이다.

| 문서 | 작성 | 대상 | 판정 | 이어진 항목 |
|---|---|---|---|---|
| [2026-10-03-codex-initial-analysis.md](2026-10-03-codex-initial-analysis.md) | Codex | 원본 저장소 `dab60c9` 전체 | 리팩토링 범위와 우선순위의 잠정 결론. 항목 번호 `H-01` ~ `H-07`, `T-01` ~ `T-06` | 백로그의 출처 열이 `H-`·`T-`인 항목 |
| [2026-10-03-claude-review.md](2026-10-03-claude-review.md) | Claude | 위 Codex 초기 분석 | 틀린 주장 없음, 과장 1건(H-04). Codex가 놓친 결함 `C-1` ~ `C-11`을 더했다 | 백로그의 출처 열이 `C-`인 항목, D-05의 평가 자료 목록 |
| [2026-10-09-codex-pr51-pr53.md](2026-10-09-codex-pr51-pr53.md) | Codex | PR #51(LFS push 훅), PR #53(TS 전환 3단계) | #51 결함 없음. #53 P3 타입 계약 1건 | FE-18 |
| [2026-10-10-codex-pr55.md](2026-10-10-codex-pr55.md) | Codex | PR #55(`app`·`features`·`shared` 폴더 이동) | 부분 동의. D-P 의존 방향 위반 1건(P2) | FE-20 |
| [2026-10-10-codex-pr57.md](2026-10-10-codex-pr57.md) | Codex | PR #57(TS 전환 4단계 auth) | 동의 | 없음 |
| [2026-10-11-codex-pr59.md](2026-10-11-codex-pr59.md) | Codex | PR #59(TS 전환 4단계 map) | 동의 | 없음 |
| [2026-10-22-codex-pr72.md](2026-10-22-codex-pr72.md) | Codex | PR #72(GCS 저장소 모드 제거) | 기능 결함 없음. P3 문서 수치 오류 1건 | DOC-02, BE-04 |
| [2026-10-22-codex-pr78.md](2026-10-22-codex-pr78.md) | Codex | PR #78(Spring Boot 4.1 전환) | 기능 회귀 없음. P3 테스트 단언 1건. 버전 덮어쓰기 유지 권고 | BE-05 |
| [2026-10-22-codex-pr80.md](2026-10-22-codex-pr80.md) | Codex | PR #80(에이전트 협업 문서 정리) | 동의. 신규 지적 없음. 기존 FE-13의 CardHeader 설명 오류는 참고사항 | 없음 |
| [2026-10-29-codex-pr84.md](2026-10-29-codex-pr84.md) | Codex | PR #84(채팅 REST 참가자 검사·구매자 식별) | 기능 변경 동의. 신규 기능 결함 없음. BE-03 테스트 현황 설명의 P3 보완 권고 | 없음(BE-03 설명 보완) |
| [2026-10-29-claude-pr82.md](2026-10-29-claude-pr82.md) | Claude (독립 리뷰 서브에이전트) | PR #82(구해요 글·댓글 작성자를 인증 주체로 확인) | 동의. 답글 테스트 공백 1건, 문서 지적 3건, 댓글 닉네임 저장값 결정 1건 | SEC-17, SEC-18, BE-07, BE-08, BE-09 |
| [2026-12-22-claude-pr90.md](2026-12-22-claude-pr90.md) | Claude | PR #90(회원 조회의 이메일 제거, 미사용 회원 수정·삭제 API 삭제) | 동의. P3 보완 2건(`Allow` 헤더 단언, 번들 크기 기준선), D-07은 사용자 결정임을 확인 | 없음 |
| [2026-12-22-gemini-pr92.md](2026-12-22-gemini-pr92.md) | Gemini | PR #92(프론트엔드 전이 의존성 취약점 12건 수정, SEC-19) | 동의. 병합 차단 결함 및 보완 사항 없음 | 없음 |
| [2026-12-22-gemini-pr100.md](2026-12-22-gemini-pr100.md) | Gemini | PR #100(알림 구독의 사용자 확인을 JWT 인증으로 통일, SEC-03) | 동의. 병합 차단 결함 없음. P3 참고 2건(알림 경로 헤더 폴백, 테스트 emitter 정리) | 없음 |
| [2026-12-22-gemini-pr102.md](2026-12-22-gemini-pr102.md) | Gemini | PR #102(실시간 채팅의 연결 인증과 방 참가자 검사, SEC-04) | 동의. 병합 차단 결함 없음. P3 참고 2건(`salePostId` 위조 테스트 입력값, `accessor == null` 방어) | 없음 |
| [2026-12-22-gemini-pr105.md](2026-12-22-gemini-pr105.md) | Gemini | PR #105(소셜 로그인 쿠키의 Java 역직렬화 제거, SEC-05) | 동의. 병합 차단 결함 없음. P3 보완 1건(`registration_id` 누락 쿠키 미처리 예외), 참고 1건(`encode` null 방어) | 없음 |
| [2026-12-22-gemini-pr106.md](2026-12-22-gemini-pr106.md) | Gemini | PR #106(허용 출처를 `ALLOWED_ORIGINS` 설정으로 제한, SEC-09) | 동의. 병합 차단 결함 및 보완 사항 없음 | 없음 |
| [2026-12-29-gemini-pr111.md](2026-12-29-gemini-pr111.md) | Gemini | PR #111(refresh 토큰으로 일반 API를 호출할 수 없게 토큰 종류를 구분, SEC-07) | 동의. 병합 차단 결함 없음. P3 보완 1건(로그아웃 API 테스트 공백), 문서 참고 2건(`BE-12`·`MOD-07`), 백로그 선행 관계 의견(`BE-13 → BE-11·BE-12`) | 없음 |
| [2026-12-29-gemini-pr115.md](2026-12-29-gemini-pr115.md) | Gemini | PR #115(외부 키 없이 로컬에서 전체 서비스 실행하기, OPS-12) | 동의. 병합 차단 결함 없음. P3 보완 1건(`docs/backlog.md`의 `OPS-12` 완료 이동), 참고 2건(`application.yml` 회귀 방어 범위, `compose.yaml` healthcheck 경고) | 없음 |
| [2026-12-29-gemini-pr119.md](2026-12-29-gemini-pr119.md) | Gemini | PR #119(주소를 설정한 경우에만 유해 표현 검사 실행하기, MOD-07) | 동의. 병합 차단 결함 없음. P3 보완 1건(로컬 `backend/.env` 존재 시 `ToxicFilterOptInTest` 격리) | 없음 |
| [2026-12-29-gemini-pr121.md](2026-12-29-gemini-pr121.md) | Gemini | PR #121(Flyway와 실제 MySQL 테스트 도입, OPS-01·OPS-13) | 동의. 병합 차단 결함 없음. P3 참고 3건(`@MySqlTest` 확장 시 컨테이너 수명, `CyclicBarrier` 타임아웃, `dialect` 경고·시간대) | 없음 |
| [2026-12-29-gemini-pr123.md](2026-12-29-gemini-pr123.md) | Gemini | PR #123(긴 판매글 본문과 채팅 메시지를 저장할 수 있게 수정, BE-15) | 동의. 병합 차단 결함 없음. P3 보완 1건(`GlobalExceptionHandler` `cause` 체인 탐색), 참고 1건(중복 오류 HTTP 경로 테스트) | 없음 |
| [2026-12-29-gemini-pr126.md](2026-12-29-gemini-pr126.md) | Gemini | PR #126(모바일 본문 폭과 잘못된 책 상태 표시 수정, UX-01·UX-02) | 동의. 병합 차단 결함 없음. P3 참고 2건(`Wanted` 필터 행 `minmax(0, 1fr)`, 비한국어 `MyBookstore` 탭 폭) | 없음 |
| [2026-12-29-gemini-pr128.md](2026-12-29-gemini-pr128.md) | Gemini | PR #128(API 호출을 공통 클라이언트로 통일, FE-03) | 동의. 병합 차단 결함 없음. P3 참고 3건(401 시 `user` 정리·동기 `alert`, `SEC-06` 쿠키 전환 시 401 판정 조건, 린트 가드 범위) | 없음 |
| [2026-12-29-gemini-pr93.md](2026-12-29-gemini-pr93.md) | Gemini | PR #93(minor·patch 의존성 업데이트 — Spring Boot 4.2.1·TS 7.1·oxlint 1.99·Node 26.15.1, OPS-14) | 동의. 병합 차단 결함 없음. P3 보완 1건(`docs/backlog.md` `OPS-11` ②번 정리), 참고 1건(`FE-37` 재활성화 시 기존 disable 주석 정리) | 없음 |
| [2026-12-29-gemini-pr130.md](2026-12-29-gemini-pr130.md) | Gemini | PR #130(찜·조회·채팅 기록이 있는 판매글도 삭제할 수 있게 수정, BE-16) | 동의. 병합 차단 결함 없음. P3 참고 2건(`ChatReservationService.upsert` null 방어, 삭제 글 수정·사진 추가 테스트) | 없음 |
| [2026-12-29-gemini-pr132.md](2026-12-29-gemini-pr132.md) | Gemini | PR #132(신고된 글도 삭제할 수 있고 관리자는 삭제된 글을 볼 수 있게 수정, BE-17·BE-18) | 동의. 병합 차단 결함 없음. P3 참고 2건(`WantedOwnershipTest` 비소유자 삭제 단언, 관리자 조회 시 조회수·최근 본 글 기록) | 없음 |
| [2026-12-30-gemini-pr134.md](2026-12-30-gemini-pr134.md) | Gemini | PR #134(로그인 토큰을 HttpOnly 쿠키로 옮기고 채팅·알림 재연결 추가, SEC-06·FE-05) | 동의. 병합 차단 결함 없음. P3 참고 3건(`AuthService` 만료 직전 `<= 0` ms 경계, `AuthCookieTest` 동시 경합 테스트, `ChatRoom` `onConnect` `active` 가드) | 없음 |
