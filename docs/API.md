# 착착트립 API 명세

우리 팀 API의 **기준** 문서예요. API를 만들거나 고치기 전에 이 파일을 먼저 보고, 바꿀 때는 `CLAUDE.md`의 API 규칙을 따라요.

- **사람이 볼 곳:** 맨 위 [한눈에 보기](#한눈에-보기) 표만 보면 돼요.
- **Claude가 볼 곳:** 아래 상세. 요청·응답 필드 이름과 타입, 오류 문장은 이 문서와 똑같이 만들어요.
- 백엔드 뼈대에 Swagger(springdoc-openapi v3)를 붙이면, 실제 코드 기준 문서는 Swagger 화면(`/swagger-ui.html`)에서도 볼 수 있어요. 둘이 다르면 이 파일이 기준이에요.

목차: [상태 표시](#상태-표시) · [담당 번호](#담당-번호) · [한눈에 보기](#한눈에-보기) · [공통 규칙](#공통-규칙) · [공통 데이터](#공통-데이터) · [①](#-회원홈알림-member) · [②](#-여행일정점검장소-trip) · [③](#-ai-일정-plan) · [④](#-여행-중-판별-live) · [⑤](#-여행-후지도-부가-after) · [서로 맞춰야 하는 API](#서로-맞춰야-하는-api) · [정해야 할 것](#정해야-할-것)

## 상태 표시

| 상태 | 뜻 |
|---|---|
| 있음 | 요청·응답이 정해진 API. 이 모양대로 만들어요 |
| 확인 필요 | 화면은 있는데 API가 아직 안 정해졌어요. 주소는 **후보**일 뿐이에요. 담당자가 정한 뒤 이 파일에 상세를 채워요 |
| 삭제 예정 | 이제 안 쓰는 API예요. 새로 만들지 않아요 |

## 담당 번호

| 번호 | 담당 | 맡은 일 | 앞단 폴더 |
|---|---|---|---|
| ① | 이상재 | 회원·홈·알림 (+공통 UI) | `views/member`, `components/member` |
| ② | 이찬기 | 여행·일정 관리·점검·장소 검색·상세 | `views/trip`, `components/trip` |
| ③ | 김주형 | AI 일정 만들기·예약 캡처·숙소 핀·링크·테마 | `views/plan`, `components/plan` |
| ④ | 신예지 | 여행 중 판별 엔진 (도착·지연·대안) | `views/live`, `components/live` |
| ⑤ | 박석진 | 여행 후·지도 부가 (회고·앨범·결제 메모·길 안내·편의시설) | `views/after`, `components/after` |

담당은 10/30에 확정했어요. 아래 표와 문서에서는 짧게 번호(①~⑤)로 불러요.

## 한눈에 보기

### ① 회원·홈·알림 (member)

| 메서드 · 주소 | 하는 일 | 호출 화면 | 상태 |
|---|---|---|---|
| `POST /api/auth/login` | 로그인 (세션 쿠키 발급) | member/LoginView | 있음 |
| `GET /api/auth/me` | 새로고침 후 로그인 상태 확인 | router/index.js (화면 이동 전마다) | 있음 |
| `POST /api/auth/logout` | 로그아웃 | member/MyView | 있음 |
| `POST /api/auth/signup` | 회원가입 | member/SignupView | 있음 |
| `GET /api/auth/check-id` | 아이디 중복 확인 | member/SignupView | 있음 |
| `GET /api/config/public` | 카카오 지도 JS 키 | 지도를 그리는 모든 화면 | 있음 |
| `GET /api/members/me` | 내 정보 (이름·아이디) | member/ProfileEditView | 있음 |
| `PUT /api/members/me` | 이름(닉네임) 수정 (프로필 사진은 칸이 없어 아직 안 함) | member/ProfileEditView | 있음 |
| `PUT /api/members/me/password` | 비밀번호 바꾸기 (지금 비밀번호 확인) | member/ProfileEditView | 있음 |
| `GET·PUT /api/members/me/style` | 여행 스타일 (속도·좋아하는 곳·걷기·이동 수단·비 오면 실내) | member/StyleEditView, member/SignupView | 확인 필요 |
| `GET·PUT /api/members/me/alarms` | 알림 설정 (출발·지연·날씨 켜기/끄기, 출발 몇 분 전) | member/MyView | 확인 필요 |
| `GET /api/notifications` | 내 알림 최근 50개 + 안 읽은 수 (열 때 일정 알림을 만듦) | member/NotificationsView, member/NotiBell (홈·여행 중 종 아이콘) | 있음 |
| `POST /api/notifications/{id}/read` | 알림 하나 읽음 | member/NotificationsView | 있음 |
| `POST /api/notifications/read-all` | 모두 읽음 | member/NotificationsView | 있음 |
| `POST /api/share` | 내 여행의 공유 링크 만들기 (이미 있으면 같은 링크) | live/LiveView ([일정 공유]) | 있음 (11/16) |
| `GET /api/share/{code}` | 공유 링크로 일정 보기 (로그인 없이) | member/ShareView (`/s/{code}`) | 있음 (11/16) |
| `GET /api/friends` · `GET /api/members/search?q=` · `POST /api/friends/requests` | 친구 목록·아이디 검색·친구 요청 | member/FriendInviteView | 확인 필요 |
| `GET·PUT·DELETE /api/location-logs` | 내 위치 기록 보기·보관 기간·모두 지우기 | member/LocHistoryView | 확인 필요 |
| `POST /api/auth/email-code` | 이메일 인증번호 보내기 (회원가입·계정 찾기) | member/SignupView, member/FindAccountView | 있음 |
| `POST /api/auth/email-code/verify` | 인증번호 확인 (계정 찾기면 아이디도 알려 줌) | member/SignupView, member/FindAccountView | 있음 |
| `POST /api/auth/reset-password` | 계정 찾기: 새 비밀번호로 바꾸기 | member/FindAccountView | 있음 |
| (주소 미정) | 간편 로그인 (카카오·네이버·구글) | member/LoginView | 확인 필요 |

### ② 여행·일정·점검·장소 (trip)

| 메서드 · 주소 | 하는 일 | 호출 화면 | 상태 |
|---|---|---|---|
| `GET /api/trips` | 내 여행 목록 | trip/MainView, trip/TripsView | 있음 |
| `POST /api/trips` | 여행 저장 (일정 칸까지 한 번에) | trip/PlanCheckView | 있음 |
| `GET /api/trips/{id}` | 여행 상세 | trip/TripDetailView, trip/TripDetailTodayView, live/LiveView | 있음 |
| `PUT /api/trips/{id}` | 여행 정보 수정 (이름·날짜·인원·수단) | (화면 아직 없음) | 있음 |
| `DELETE /api/trips/{id}` | 여행 삭제 = 휴지통으로 (11/04) | trip/MainView 등 | 있음 |
| `GET /api/trips/trash` | 휴지통 목록 | member/TrashView | 있음 |
| `DELETE /api/trips/trash` | 휴지통 비우기 | member/TrashView | 있음 |
| `POST /api/trips/{id}/restore` | 휴지통에서 꺼내기 | member/TrashView | 있음 |
| `DELETE /api/trips/{id}/trash` | 휴지통의 여행 영구 삭제 | member/TrashView | 있음 |
| `POST /api/trips/{id}/start` | 여행 시작 | trip/MainStartView, trip/TripDetailTodayView | 있음 |
| `POST /api/trips/{id}/archive` | 진행 중인 여행 보관 | trip/TripDetailTodayView | 있음 |
| `POST /api/trips/{id}/finish` | 여행 마치기 | live/LiveView | 있음 |
| `POST /api/trips/{id}/stops` | 일정 칸 추가 | trip/PlanManualView, trip/PlanEditView | 있음 |
| `PUT /api/trips/{id}/stops/{stopId}` | 일정 칸 수정 | live/PinEditView (trip/StopEditView는 11/04부터 `PUT /stops`로 한 번에) | 있음 |
| `DELETE /api/trips/{id}/stops/{stopId}` | 일정 칸 삭제 | (화면은 11/04부터 아래 `PUT /stops`) | 있음 |
| `PUT /api/trips/{id}/stops` | 일정 칸 전부 한 번에 저장 (순서·수정·빼기) | trip/PlanEditView | 있음 (11/04) |
| `GET /api/trips/{id}/chats` | 이 여행의 대화 기록 | plan/PlanChatView, after/RetroView | 있음 |
| `POST /api/trips/{id}/chats` | 대화 기록 저장 | plan/PlanChatView, live/LiveView | 있음 |
| `POST /api/plans/check?day=1` | 하루 일정 점검 (이동시간·영업시간·휴무·고정 일정 여유) | trip/PlanCheckView | 있음 |
| `GET /api/places/search` | 장소 검색 (이름·분류) | plan/PlaceSearchView, trip/PlanManualView | 있음 |
| `GET /api/places/nearby` | 근처 장소 | trip/PlanManualView | 있음 |
| `GET /api/places/popular` | 요즘 인기 장소 (다른 회원들의 최근 30일 여행 기록) | trip/MainView | 있음 |
| `POST /api/places/photos/trip` | 한 일정의 칸들 사진 `[{key, name, address}]` → `[{placeId(=key), imageUrl, siteName, linkUrl}]` (카카오 이미지 검색, 일정 안에서 안 겹침) | trip/MainView, trip/PlanCheckView | 있음 |
| `GET /api/places/photos` | 장소들의 사진 (DB → 카카오 블로그 검색) | trip/MainView (PopularPlaces) | 있음 |
| `GET /api/places/areas` | 어디로 가요? 서울 구·동 찾기 (카카오) | plan/PlaceSearchView (`?mode=area`) | 있음 |
| `GET /api/places/locations/hubs` | 출발지 추천: 근처 지하철역·구청·시청 (카카오) | plan/PlaceSearchView (`?mode=origin`) | 있음 |
| `GET /api/places/locations` · `/locations/here` | 어디서 출발해요? · 꼭 지킬 시간(예약한 곳) 역·건물·가게·주소 찾기 · 현재 위치 주소 (카카오) | plan/PlaceSearchView (`?mode=origin`, `?mode=fixed`) | 있음 |
| `GET /api/places/locations/stays` | 숙소 위치 찍기: 숙소(호텔·모텔·게스트하우스 등)만 찾기, 없으면 주소 (카카오) | plan/StayPinView | 있음 |
| `GET /api/places/{id}` | 장소 상세 (영업시간·리뷰) | trip/PlaceView | 있음 |
| (주소 미정) | 챙길 것 목록 | trip/TripDetailView (PackList) | 확인 필요 |

### ③ AI 일정 (plan)

| 메서드 · 주소 | 하는 일 | 호출 화면 | 상태 |
|---|---|---|---|
| `POST /api/plans/chat` | 사용자 말 → 여행 조건 정리 (Gemini) | plan/PlanChatView | 있음 |
| `POST /api/plans/generate` | 조건 → 일정 초안 (저장 안 함) | (화면은 11/04부터 아래 `/generate/stream`) → trip/PlanCheckView | 있음 |
| `POST /api/plans/generate/stream` | 위와 같음 + 단계마다 진행 알림 (SSE) | plan/GeneratingView → trip/PlanCheckView | 있음 (11/04) |
| `GET /api/themes` · `GET /api/themes/{id}` | 테마 코스 목록·상세 | plan/ThemeView, trip/MainView | 확인 필요 |
| `POST /api/plans/capture` | 예약 캡처 사진 → 장소 이름·시각 (고정 일정) | plan/ReserveCaptureView | 있음 |
| `POST /api/plans/capture/stay` | 숙소 예약 캡처 → 숙소 이름·주소·체크인·체크아웃 + 위치 | plan/StayPinView | 있음 |
| `POST /api/plans/capture/receipt` | 영수증 사진 → 가게·결제 시각·합계 + 장소 (결제 후보) | after/PayMemoView(⑤가 연결) | 확인 필요 (11/12 ③ 추가, ⑤ 석진 확인 전) |
| `GET /api/plans/places` | 직접 고르기 지도: 종류별 장소 (들를 곳은 카카오 보충) | trip/PlanManualView | 있음 |
| `GET /api/plans/areas` | 추천 지역 (종류마다 리뷰가 많은 서울 구) | plan/PlanAiView | 있음 |
| `GET·POST /api/my/places` · `DELETE /api/my/places/{placeId}` | 내 장소 (친구 소식에서 저장, 식당·카페·놀거리) | plan/MyPlacesView, member/MyView (SavePlaceButton) | 있음 (11/06) |
| `GET /api/plans/links/recommended` | 추천 게시물 목록 (파일 기반, 지금은 비어 있음) | plan/PlanAiView | 있음 |
| `POST /api/plans/dong-types` | 한 구의 행정동 특색 (동 지도 색칠) | plan/DongPicker | 있음 |
| `POST /api/plans/route-options` | [동선 최적화] 이동 시간이 짧은 순서 후보 최대 5개 | trip/TripDetailView, trip/PlanEditView | 있음 |
| `POST /api/plans/route-order` | [동선 정리] 하루 일정의 새 순서 (최근접 이웃 + 2-opt). AI 일정과 같은 함수 | trip/PlanManualView | 있음 |
| `POST /api/plans/links` | 인스타·유튜브·네이버(블로그·지도) 링크 → 장소 추출 | plan/PlanAiView (WishLinks) | 있음 |
| `GET /api/plans/weather` | 여행 날짜 날씨(기온·습도·하늘·비 시작 시각) + 기온별 옷차림. 기상청 단기예보라 3일 뒤까지 | trip/PlanCheckView (TripWeather) | 있음 (11/06) |
| `GET /api/plans/hangang-bus` | 예약까지 시간이 많이 뜰 때 한강버스로 가는 방법 하나 (없으면 204) | after/RouteGuideView (HangangBusOption, ⑤ 석진 OK) | 있음 (11/16) |
| (주소 미정) | 숙소 핀 | plan/StayPinView | 확인 필요 |

---

## ④ 여행 중 판별 (live)

| 메서드 · 주소 | 하는 일 | 호출 화면 | 상태 |
|---|---|---|---|
| `POST /api/trips/{id}/live/track` | GPS 한 점 저장 + 도착·출발 기록 | live/LiveView | 있음 |
| `POST /api/trips/{id}/live/status` | 지금 상황 다시 계산 (알림·여유·날씨) | live/LiveView, live/LiveDelayView | 있음 |
| `POST /api/trips/{id}/live/assist` | 여행 중 채팅 (Gemini가 말 분류) | live/LiveView (AI 채팅 AskPanel) | 있음 |
| `POST /api/trips/{id}/live/recommend` | 반경 안 평점 상위 3곳 추천 | live/LiveView (AI 채팅 AskPanel) | 있음 |
| `POST /api/trips/{id}/live/insert` | 추천 장소를 다음 일정으로 넣기 (`replaceStopId`면 그 칸 자리에) | live/LiveView (AI 채팅 AskPanel, 놓친 예약 비슷한 가게 SimilarSearch) | 있음 |
| `POST /api/trips/{id}/live/skip` | 못 가게 된 일정 빼고 다음 장소로 (11/12) | live/LiveView (놓침 카드) | 있음 |
| `POST /api/trips/{id}/live/link-fit` | 링크로 찾은 장소를 남은 일정에 넣어 보기 (저장 안 함) | live/LiveView (LinkAddSheet), live/LinkFitView | 있음 |
| `POST /api/trips/{id}/live/alternatives` | 대안 A·B·C 만들기 | live/AlternativesView, live/AltTrimView, live/AltDropView, live/AltSwapView | 있음 |
| `POST /api/trips/{id}/live/apply` | 고른 대안을 일정에 반영 | live/AltTrimView, live/AltDropView, live/AltSwapView → live/AppliedView | 있음 |
| `POST /api/trips/{id}/live/preview` | 직접 고친 남은 일정 계산 (저장 안 함) | live/AlternativesView, live/AltTrimView, live/AltDropView, live/AltSwapView | 있음 |
| `GET /api/trips/{id}/live/swap-candidates` | 바꿀 장소 후보 (바꿨을 때 여유 포함) | live/AltSwapView | 있음 |
| `POST /api/live/rag/embed` | 리뷰 RAG 준비: 주요 동선 500m 안 리뷰 임베딩 채우기 (개발용) | 화면 없음 | 있음 (11/15) |
| `POST /api/live/rag/rank` | 후보 가게를 분위기로 줄 세워 보기 (개발·평가용) | 화면 없음 | 있음 (11/15) |
| `POST /api/live/rag/compare` | 같은 후보에서 A(글자)·B(벡터)·C(RAG) 결과 비교 (평가용, `docs/rag-eval/run_eval.py`) | 화면 없음 | 있음 (11/16) |
| (주소 미정) | 줄서기 대기 시간 반영 | live/LiveView | 확인 필요 |
| (주소 미정) | "그냥 갈게요" (늦어도 그대로 가기) | member/LockDelayView, member/LockPushView | 확인 필요 |

### ⑤ 여행 후·지도 부가 (after)

| 메서드 · 주소 | 하는 일 | 호출 화면 | 상태 |
|---|---|---|---|
| `GET /api/trips/{id}/retro` | 회고: 계획 vs 실제 + GPS 선 | after/RetroView | 있음 |
| `GET·POST /api/trips/{id}/payments` | 결제 내역 목록·하나 저장 (일정 칸은 결제 시각으로 자동, 낸 사람 `payer`) | after/RetroView (11/07), 나중에 after/PayMemoView, member/LockPayView | 있음 (11/07) |
| `PUT /api/trips/{id}/payments/{paymentId}/payer` | 결제의 낸 사람 바꾸기 (정산용) | after/RetroView | 있음 (11/07) |
| `DELETE /api/trips/{id}/payments/{paymentId}` | 결제 하나 지우기 | after/RetroView | 있음 (11/07) |
| `PUT /api/trips/{id}/companions/{companionId}/share` | 더치페이 낼 돈 직접 정하기 (null이면 자동) | after/RetroView | 있음 (11/07) |
| `GET·POST /api/trips/{id}/companions`, `PUT·DELETE /api/trips/{id}/companions/{companionId}` | 같이 간 사람 목록·추가·이름 바꾸기·빼기 (정산의 낸 사람) | after/RetroView | 있음 (11/07) |
| `GET /api/trips/{id}/card-transactions` | 카드 승인내역 (CODEF 연결, 샌드박스·키 없음이면 다녀온 곳으로 만든 목업) | after/RetroView | 있음 (11/07) |
| `GET·POST·PUT /api/cards` | 결제 카드 등록·기본 카드 | after/CardAddView, member/MyView | 확인 필요 |
| `GET /api/albums` | 앨범: 내 지난 여행별 사진 앞 8장 + 개수 | after/AlbumView | 있음 (11/06) |
| `GET /api/trips/{id}/photos` | 한 여행의 사진·영상 전체 (찍은 순) | after/RetroView, after/AlbumView(더보기) | 있음 (11/06) |
| `POST /api/photos` | 사진·영상 여러 개 올리기 → 찍은 시각으로 여행·장소 자동 분류 | after/AlbumView | 있음 (11/06) |
| `GET /api/photos/{photoId}/file` | 사진·영상 파일 (`<img>`·`<video>` 주소) | after/AlbumView, after/RetroView | 있음 (11/06) |
| `GET /api/trips/{id}/shorts` | 추억 쇼츠: 사진마다 AI 감성 자막 + 여행 분위기 | after/ShortsView | 있음 (11/14) |
| `GET /api/route` | 길 안내: 경로선 + 단계별 안내 (도보·버스·지하철·택시) | after/RouteGuideView | 있음 |
| `GET /api/amenities/nearby?kind=` | 근처 화장실·쓰레기통 | after/RouteGuideView, live/LiveView | 확인 필요 |
| `POST /api/trips/{id}/visits` | 일정에 없던 곳 "들렀어요" 기록 | live/LiveView, member/LockStayView | 확인 필요 |

### 삭제 예정

| 메서드 · 주소 | 이유 |
|---|---|
| `POST /api/chat` | Gemini 테스트용. 화면에서 안 씀 |
| `GET /db-test` | DB 연결 확인용 |

---

## 공통 규칙

| 항목 | 규칙 |
|---|---|
| 주소 | 모두 `/api`로 시작 |
| 성공 응답 | HTTP 200 + 응답 본문 그대로. `{code, data}` 같은 봉투로 감싸지 않음 |
| 실패 응답 | HTTP 상태 코드 + `{"message": "화면에 그대로 보여 줄 한국어 문장"}` |
| 로그인 | `POST /api/auth/login`이 주는 세션 쿠키(JSESSIONID)로 유지. 화면은 `fetch(..., { credentials: 'include' })`로 쿠키를 같이 보냄 |
| 로그인 없이 되는 주소 | `/api/auth/**`, `/api/config/public`, `GET /api/share/{code}`(11/16). 나머지는 전부 로그인 필요 → 안 했으면 401 "로그인이 필요해요." |
| 시간 | `"HH:mm"` 24시간제 (예: `"14:30"`), 한국 시간. 날씨 시각만 `"HH:00"` |
| 날짜 | `"yyyy-MM-dd"`. 날짜+시각은 도착·출발 기록이 `"yyyy-MM-ddTHH:mm:ss"`, 대화 기록이 `"yyyy-MM-ddTHH:mm"` |
| 단위 | 시간 길이는 모두 **분**, 거리는 모두 **m**. 초 단위 필드 없음 |
| 여유(slack) | `slackMin` = 계획 시각 − 예상 도착(분). **음수면 그만큼 늦음** |
| 좌표 | `lat`(위도), `lng`(경도), WGS84. 경로선 `coords`는 `[[위도, 경도], ...]` (GeoJSON의 [경도, 위도]와 반대) |
| 상태값 | 모두 영어 소문자. 여행 `planned / ongoing / done`, 일정 칸 `todo / done / skipped`, 구간 수단 `walk / transit / taxi` |
| null | 값이 없으면 키는 있고 값이 `null`. 표의 "(null 가능)"이 이 경우 |

**HTTP 상태 코드:** 400 입력 오류 · 401 로그인 필요 · 404 없음 · 409 충돌 · 422 일정 생성 실패 · 502·503·504 외부 API(Gemini 등) 문제 · 500 처리하지 못한 오류

**모든 API 공통 오류**

| 경우 | 응답 |
|---|---|
| JSON이 깨졌거나 타입이 틀림 | 400 "요청 형식이 올바르지 않아요." |
| 필수 쿼리 값이 없음 | 400 "{이름} 값이 필요해요." (예: "q 값이 필요해요.") |
| 그 밖의 예외 | 500 "서버 오류가 났어요. 잠시 후 다시 시도해 주세요." |

---

## 공통 데이터

여러 API가 같이 쓰는 모양이에요. 바꾸면 쓰는 쪽이 다 깨지니까, 바꾸기 전에 [서로 맞춰야 하는 API](#서로-맞춰야-하는-api)를 꼭 봐요.

### Trip (여행) · DB `trip`

| 필드 | 타입 | 설명 |
|---|---|---|
| id | number | 여행 번호 |
| memberId | number | 주인 회원 번호. 요청에 보내도 무시하고 로그인한 회원으로 채움 |
| title | string | 여행 이름 1~60자 (앞뒤 공백 제거) |
| startDate | string | 시작 날짜 |
| endDate | string | 끝 날짜. 기간 1~30일 (끝 ≥ 시작) |
| people | number | 동행 인원 1~20 |
| transports | string[] | 이동 수단 1개 이상: `bus`, `subway`, `walk`, `taxi`, `car` (DB에는 `"subway,bus,walk"` 문자열로 저장) |
| status | string | `planned` / `ongoing` / `done`. 요청 값은 무시하고 start·finish로만 바뀜 |
| archived | boolean | 보관함에 있는 여행 (`planned`인데 시작한 적 있음, `started_at`으로 구분) |
| stopCount | number (null 가능) | **목록(`GET /api/trips`)에서만** 값이 있음: `skipped`가 아닌 일정 칸 수. 다른 응답에서는 `null` |
| stops | Stop[] | 일정 칸 목록. 목록 응답에서는 항상 `[]`. 상세에서는 `day → time → id` 순 |

```json
{ "id": 12, "memberId": 3, "title": "서울 하루", "startDate": "2026-10-20", "endDate": "2026-10-20",
  "people": 2, "transports": ["subway", "bus", "walk"], "status": "planned", "stopCount": null, "stops": [] }
```

### Stop (일정 한 칸) · DB `trip_stop`

| 필드 | 타입 | 필수 | 설명 |
|---|---|---|---|
| id | number (null 가능) | | 일정 칸 번호. 저장 전 초안이면 `null` |
| tripId | number (null 가능) | | 속한 여행 번호. 초안이면 `null` |
| day | number | 필수 | 몇째 날 (1부터, 여행 일수 이하) |
| placeId | string (null 가능) | | 우리 DB 장소 id (`retrip_place.id`, UUID). DB에 없는 id를 보내면 서버가 `null`로 바꿈 |
| name | string | 필수 | 장소 이름 1~120자 |
| category | string (null 가능) | | 분류 (60자까지) |
| address | string (null 가능) | | 주소 (200자까지) |
| lat | number | 필수 | 위도 -90~90 |
| lng | number | 필수 | 경도 -180~180 |
| time | string | 필수 | 시작 시각 `HH:mm` |
| stay | number | 필수 | 머무는 시간(분) 0~720 |
| fixed | boolean | | 늦으면 안 되는 일정(공연·예약). 안 보내면 `false` |
| mode | string (null 가능) | | 앞 장소에서 오는 수단 `walk` / `transit` / `taxi`. 다른 값은 `null`로 바뀜. `null`이면 거리로 자동 (700m 미만 도보) |
| memo | string (null 가능) | | 메모 200자까지 |
| state | string | | `todo`(갈 곳) / `done`(다녀옴) / `skipped`(뺌). 기본 `todo`. 추가할 때는 보내도 `todo`로 저장 |
| importance | string | | 중요도 `must`(꼭) / `maybe`(가능하면) / `drop`(빼도 됨). 기본·이상한 값은 `maybe`. 수정 때 안 보내면 원래 값 (11/03 추가) |
| arrivedAt | string (null 가능) | | GPS로 150m 안에 들어온 시각. `live/track`이 기록하고 요청 값은 무시 |
| departedAt | string (null 가능) | | 출발한 시각. 200m 밖으로 두 번 연속 나갔거나, 다음 칸에 도착한 시각 |

```json
{ "id": 101, "tripId": 12, "day": 1, "placeId": "e70caff5-27cf-5c76-a1f3-201b7032d672",
  "name": "경복궁", "category": "관광지", "address": "서울 종로구 사직로 161", "lat": 37.5796, "lng": 126.977,
  "time": "10:00", "stay": 90, "fixed": false, "mode": null, "memo": "", "state": "todo", "importance": "maybe",
  "arrivedAt": null, "departedAt": null }
```

### 장소 카드 (Place card)

장소 검색·근처·상세·여행 중 추천이 모두 이 모양을 기본으로 써요.

| 필드 | 타입 | 설명 |
|---|---|---|
| id | string | 장소 id (`retrip_place.id`) |
| name | string | 이름 |
| category | string | 분류 (`biz_type`, 없으면 관광공사 분류: 관광지·문화시설·축제·행사·레포츠·숙박·쇼핑·음식점) |
| address | string (null 가능) | 주소 |
| lat, lng | number | 좌표 |
| rating | number (null 가능) | 평점 |
| reviewCount | number (null 가능) | 리뷰 수 |
| naverUrl | string | 네이버 지도 주소 (DB `map_url`, 없으면 네이버 지도 검색 링크) |
| distance | number (없을 수 있음) | 기준점에서 거리(m, 정수). **기준 좌표가 있을 때만 키가 생김** |

```json
{ "id": "e70caff5-27cf-5c76-a1f3-201b7032d672", "name": "경복궁", "category": "관광지", "address": "서울 종로구 사직로 161",
  "lat": 37.5796, "lng": 126.977, "rating": null, "reviewCount": null, "naverUrl": "https://map.naver.com/p/search/...", "distance": 240 }
```

### 영업 정보 (openInfo)

도착 예상 시각 기준 영업 상태예요. `/live/recommend`의 장소 카드에 합쳐지고, `/live/status`·`/live/alternatives`의 일정 칸에 일부(`closeAt`, `closedReason`, `closingSoon`)가 들어가요. **상황에 따라 키 자체가 없을 수 있어요.**

| 필드 | 타입 | 언제 있나 | 설명 |
|---|---|---|---|
| open | boolean (null 가능) | 항상 | 도착할 때 열려 있나. 영업시간 정보가 없으면 `null` |
| closedReason | string | 닫혀 있을 때만 | `"오늘 휴무 (매주 화요일)"`, `"11:00에 문을 열어요"`, `"22:00에 영업이 끝나요"` |
| closeAt | string | 영업시간을 알고 24시간 영업이 아닐 때 | 닫는 시각 `HH:mm` |
| minutesLeft | number | 열려 있을 때 | 도착 후 닫을 때까지 남은 분 |
| closingSoon | boolean | 열려 있을 때 | 남은 분 ≤ max(60, 머무는 분) |

### 구간 (Leg)

`/plans/check`의 `legs`에 나와요. `stops[].leg`에는 `coords`만 빠진 모양이 들어가요.

| 필드 | 타입 | 설명 |
|---|---|---|
| minutes | number | 이동 시간(분) |
| meters | number | 이동 거리(m) |
| walkMinutes | number | 그중 걷는 시간(분). 대중교통이면 역·정류장까지·갈아탈 때 걷는 시간(TMAP·ODsay 값, 없으면 걷는 거리 ÷ 4.5km/h), 도보면 `minutes`와 같음. `minutes`에 포함 (11/04) |
| mode | string | `walk` / `transit` / `car` (**Stop.mode의 `taxi`는 여기서 `car`로 바뀜**) |
| source | string | 계산 출처 `tmap` / `odsay` / `estimate`(키가 없거나 실패해 거리로 추정) |
| detail | string (null 가능) | 탈 노선 설명 (대중교통만). 예: `"버스 6513 구로디지털단지→대림 3정거장"` |
| coords | number[][] | 경로선 `[[위도, 경도], ...]` (실패하면 출발·도착 두 점) |

---

## ① 회원·홈·알림 (member)

### `POST /api/auth/login`
로그인하고 세션 쿠키를 받아요. · 로그인 불필요 · 화면: member/LoginView

**요청**

| 필드 | 타입 | 필수 | 설명 |
|---|---|---|---|
| username | string | 필수 | 아이디 (앞뒤 공백 제거) |
| password | string | 필수 | 비밀번호 |

**응답**
```json
{ "username": "tripuser", "nickname": "여행자", "admin": false }
```
`nickname`은 null 가능, `admin`은 관리자(`ROLE_ADMIN`)인지.

**오류** 400 "아이디와 비밀번호를 입력해 주세요." · 401 "아이디 또는 비밀번호가 맞지 않아요." · 401 "회원 정보를 찾을 수 없어요."

### `GET /api/auth/me`
새로고침한 뒤 로그인 상태를 확인해요. · 로그인 불필요(안 했으면 401로 알려 줌) · 화면: router/index.js (화면 이동 전마다)

**요청** 없음

**응답** `POST /api/auth/login`과 같은 `{username, nickname, admin}`

**오류** 401 "로그인이 필요해요." · 401 "회원 정보를 찾을 수 없어요."

### `POST /api/auth/logout`
로그아웃해요 (세션 삭제). · 로그인 불필요 · 화면: member/MyView

**요청** 없음 · **응답** `{ "ok": true }` · **오류** 없음

### `POST /api/auth/signup`
회원가입해요. 자동 로그인은 안 되니까 화면이 이어서 `login`을 불러요. · 로그인 불필요 · 화면: member/SignupView

**요청**

| 필드 | 타입 | 필수 | 설명 |
|---|---|---|---|
| username | string | 필수 | 영문·숫자·`_` 4~30자 |
| password | string | 필수 | 8~72자 (BCrypt로 저장) |
| nickname | string | | 20자까지. 비우면 아이디로 저장 |
| email | string | 필수 | 이 브라우저에서 `POST /api/auth/email-code/verify`(purpose signup)로 인증을 마친 이메일 (11/03 추가) |

**응답** `{ "ok": true }`

**오류** 400 "이메일 인증을 먼저 해 주세요." · 400 "아이디는 영문·숫자·_ 4~30자예요." · 400 "비밀번호는 8~72자예요." · 400 "닉네임은 20자까지예요." · 409 "이미 쓰는 아이디예요." · 409 "이미 가입된 이메일이에요."

### `POST /api/auth/email-code`
이메일로 6자리 인증번호를 보내요 (Gmail SMTP, 보내는 계정은 `MAIL_USERNAME`). 번호는 서버 메모리에 5분만 두고, 받은 브라우저(세션)만 확인할 수 있어요. · 로그인 불필요 · 화면: member/SignupView, member/FindAccountView (11/03 추가)

**요청** `{ "email": "trip@example.com", "purpose": "signup", "username": null }`
- `purpose`: `signup`(아직 가입 안 된 이메일만) / `find`(가입된 이메일만)
- `username`: find에서 비밀번호를 찾을 때만. 그 아이디의 이메일이 맞는지 확인

**응답** `{ "expiresInSec": 300, "resendAfterSec": 60 }`

**오류** 400 "이메일 형식이 맞지 않아요." · 400 "purpose는 signup·find 중 하나예요." · 409 "이미 가입된 이메일이에요." · 404 "이 이메일로 가입한 회원이 없어요." · 404 "아이디와 이메일이 맞지 않아요." · 429 "인증번호는 1분에 한 번 받을 수 있어요." · 503 "메일 계정이 설정되지 않았어요…" · 502 "메일 계정 로그인에 실패했어요…" · 502 "인증 메일을 보내지 못했어요…"

### `POST /api/auth/email-code/verify`
인증번호를 확인해요. 맞으면 이 브라우저에서 30분 동안 "인증됨"이라 가입·비밀번호 바꾸기를 할 수 있어요. 5번 틀리면 번호를 다시 받아야 해요. · 로그인 불필요 (11/03 추가)

**요청** `{ "email": "trip@example.com", "code": "482915", "purpose": "signup" }`

**응답** `{ "verified": true }` · purpose가 `find`면 `{ "verified": true, "username": "tripuser" }`

**오류** 400 "인증번호를 먼저 받아 주세요." · 400 "인증번호 시간이 지났어요. 다시 받아 주세요." · 400 "인증번호가 맞지 않아요. (n/5)" · 400 "5번 틀려서 인증번호를 지웠어요. 다시 받아 주세요."

### `POST /api/auth/reset-password`
계정 찾기에서 이메일 인증(purpose find)을 마친 브라우저만 새 비밀번호로 바꿔요. · 로그인 불필요 (11/03 추가)

**요청** `{ "email": "trip@example.com", "newPassword": "새 비밀번호" }` (8~72자)

**응답** `{ "ok": true }`

**오류** 400 "이메일 인증을 먼저 해 주세요." · 400 "비밀번호는 8~72자예요." · 404 "이 이메일로 가입한 회원이 없어요."

### `GET /api/auth/check-id`
가입 전에 아이디를 쓸 수 있는지 확인해요. · 로그인 불필요 · 화면: member/SignupView

**요청** 주소 뒤 `?username=아이디` (예: `/api/auth/check-id?username=sangjae`)

**응답**
```json
{ "available": true }
```
`available`이 false면 이미 쓰는 아이디예요.

**오류** 400 "아이디는 영문·숫자·_ 4~30자예요."

### `GET /api/members/me`
내 정보를 줘요. · 로그인 필요 · 화면: member/ProfileEditView

**요청** 없음 · **응답** `GET /api/auth/me`와 같은 `{username, nickname, admin}` · **오류** 401 "로그인이 필요해요." · 404 "회원 정보를 찾을 수 없어요."

### `PUT /api/members/me`
이름(닉네임)을 바꿔요. 아이디는 못 바꿔요. · 로그인 필요 · 화면: member/ProfileEditView (11/03 추가)

**요청** `{ "nickname": "새 이름" }` (앞뒤 공백 빼고 1~20자)

**응답** 바뀐 `{username, nickname, admin}`

**오류** 400 "이름을 1~20자로 입력해 주세요." · 401 "로그인이 필요해요."

### `PUT /api/members/me/password`
비밀번호를 바꿔요. 지금 비밀번호가 맞아야 해요. 로그인은 그대로 유지돼요. · 로그인 필요 · 화면: member/ProfileEditView (11/03 추가)

**요청** `{ "currentPassword": "지금 비밀번호", "newPassword": "새 비밀번호" }` (새 비밀번호 8~72자, BCrypt로 저장)

**응답** `{ "ok": true }`

**오류** 400 "지금 비밀번호가 맞지 않아요." · 400 "비밀번호는 8~72자예요." · 400 "지금 비밀번호와 다른 비밀번호로 정해 주세요." · 401 "로그인이 필요해요."

### `GET /api/notifications`
내 알림함. 최근 것부터 50개와 안 읽은 수를 줘요. · 로그인 필요 · 화면: member/NotificationsView, 홈·여행 중 종 아이콘(member/NotiBell) (11/03 추가)

부를 때 내 여행을 보고 일정 알림을 먼저 만들어 둬요. 같은 알림은 한 번만 쌓여요.
- 내일 시작하는 여행(planned) → "내일 ○○ 여행이에요" (link `/trips/detail?id=`)
- 오늘이 여행 기간인데 아직 시작 안 한 여행 → "오늘 ○○ 여행 날이에요" (날마다 한 번, link `/trips/today?id=`)
- 끝난 지 3일 안 여행(done) → "○○ 여행은 어땠나요?" (link `/retro?id=`)

그 밖의 알림은 쓰는 쪽이 `NotificationService.send`로 넣어요. 지금은 ④ 여행 중 맨 위 알림(`live/status`의 alert, 같은 칸·같은 종류는 하루 한 번)과 ④ 대안 적용(`live/apply`, 적용할 때마다)이에요.

**요청** 없음

**응답**
```json
{
  "unreadCount": 2,
  "notifications": [
    { "id": 12, "kind": "trip", "level": "warn", "title": "10분 뒤 출발해야 해요", "text": "카페 출발 15:52 → 소품샵",
      "link": "/live", "readAt": null, "createdAt": "2026-11-03T15:42:10" }
  ]
}
```

| 필드 | 타입 | 설명 |
|---|---|---|
| kind | string | `trip` 여행 중 / `plan` 일정(내일·오늘 여행, 돌아보기) / `info` 날씨(비 소식) |
| level | string | `ok` / `info` / `warn` / `danger` (아이콘 색) |
| text | string (null 가능) | 설명 |
| link | string (null 가능) | 누르면 갈 화면 주소. 화면은 `?back=/notifications`를 붙여 이동 |
| readAt | string (null 가능) | 읽은 시각 `yyyy-MM-ddTHH:mm:ss`. null이면 안 읽음 |
| createdAt | string | 만든 시각 `yyyy-MM-ddTHH:mm:ss` |

**오류** 401 "로그인이 필요해요."

### `POST /api/notifications/{id}/read`
알림 하나를 읽음으로 표시해요 (이미 읽었으면 그대로). · 로그인 필요 · 화면: member/NotificationsView (11/03 추가)

**요청** 없음 · **응답** `{ "ok": true }` · **오류** 401 "로그인이 필요해요." · 404 "알림을 찾을 수 없어요." (남의 알림 포함)

### `POST /api/notifications/read-all`
내 안 읽은 알림을 모두 읽음으로 표시해요. · 로그인 필요 · 화면: member/NotificationsView (11/03 추가)

**요청** 없음 · **응답** `{ "ok": true }` · **오류** 401 "로그인이 필요해요."

### `GET /api/config/public`
지도를 그릴 카카오 JavaScript 키를 줘요. · 로그인 불필요 · 화면: 지도를 그리는 모든 화면

**요청** 없음

**응답**
```json
{ "kakaoJsKey": "5586...2b31" }
```
키가 설정돼 있지 않으면 빈 객체 `{}`.

**오류** 없음

### `POST /api/share`
내 여행의 공유 링크를 만들어요. 이미 만든 링크가 있으면 같은 코드를 돌려줘요 (한 여행에 코드 하나). · 로그인 필요 · 화면: live/LiveView [일정 공유] (11/16 추가)

**요청**
```json
{ "tripId": 858 }
```

**응답**
```json
{ "code": "Xk2b9QeR4mT0aLz7Vc1sPw", "path": "/s/Xk2b9QeR4mT0aLz7Vc1sPw" }
```
화면은 `location.origin + path`로 링크를 만들어 카카오톡으로 보내요.

**오류** 400 "공유할 여행을 골라 주세요." · 401 "로그인이 필요해요." · 404 "여행을 찾을 수 없어요." (남의 여행·휴지통 포함)

### `GET /api/share/{code}`
공유 링크로 일정을 봐요. 메모·도착 기록·출발지·인원·회원 정보는 보내지 않고, 건너뛴 칸은 빼요. · **로그인 불필요** · 화면: member/ShareView (`/s/{code}`) (11/16 추가)

**요청** 없음

**응답**
```json
{
  "title": "익선동 하루",
  "startDate": "2026-11-16",
  "endDate": "2026-11-16",
  "days": [
    { "day": 1, "stops": [
      { "time": "11:30", "name": "인사동 문화의거리", "category": "관광지", "stay": 70, "lat": 37.574, "lng": 126.985, "placeId": "tour-264353", "imageUrl": "https://…jpg" }
    ] }
  ]
}
```

**오류** 404 "공유가 끝났거나 없는 일정이에요." (없는 코드) · 404 "여행을 찾을 수 없어요." (공유한 여행이 휴지통에 있음)

---

## ② 여행·일정·점검·장소 (trip)

여행 API는 모두 **로그인한 회원의 여행만** 찾아요. 남의 여행 id를 넣으면 404 "여행을 찾을 수 없어요."예요.

### `GET /api/trips`
내 여행 목록. · 로그인 필요 · 화면: trip/MainView, trip/TripsView

**요청** 없음

**응답** `Trip[]`. `stopCount`에 값이 있고 `stops`는 항상 `[]`. 시작 날짜 최신순 → id 큰 순.

**오류** 401 "로그인이 필요해요."

### `POST /api/trips`
여행을 일정 칸까지 한 번에 저장해요. · 로그인 필요 · 화면: trip/PlanCheckView

**요청** Trip 모양

| 필드 | 필수 | 설명 |
|---|---|---|
| title, startDate, endDate, people, transports | 필수 | Trip 표 참고 |
| stops | 필수 (1개 이상) | 각 칸에서 `day, placeId, name, category, address, lat, lng, time, stay, fixed, mode, memo`를 저장. `state`·`arrivedAt` 등은 무시 |

그 밖의 키(예: `notes`, `stopCount`)는 무시해요.

**응답** 저장된 `Trip` (stops 포함, `status: "planned"`)

**오류** 400 "여행 정보가 없어요." · 400 "여행 이름을 1~60자로 적어 주세요." · 400 "여행 날짜를 확인해 주세요." · 400 "여행 기간은 1~30일이에요." · 400 "동행 인원은 1~20명이에요." · 400 "이동 수단을 하나 이상 골라 주세요." · 400 "장소를 하나 이상 담아 주세요." · 400 "이미 지난 날짜로는 여행을 만들 수 없어요." · 일정 칸 검사 오류([일정 칸 추가](#post-apitripsidstops) 참고)

### `GET /api/trips/{id}`
여행 상세 (일정 칸 포함). · 로그인 필요 · 화면: trip/TripDetailView, trip/TripDetailTodayView, live/LiveView

**요청** 경로 `id` 여행 번호

**응답** `Trip` (`stopCount`는 `null`)

**오류** 404 "여행을 찾을 수 없어요."

### `PUT /api/trips/{id}`
여행 정보(이름·날짜·인원·수단)를 고쳐요. · 로그인 필요 · 화면: (아직 없음)

**요청** 경로 `id`. 본문은 Trip 모양이지만 **`title, startDate, endDate, people, transports`만 읽어요** (`stops`, `status`는 무시)

**응답** 수정된 `Trip`

**오류** 404 "여행을 찾을 수 없어요." · `POST /api/trips`의 여행 정보 오류(이름·날짜·기간·인원·수단) · 400 "줄인 날짜 밖에 일정이 있어요. 그 일정을 먼저 옮기거나 지워 주세요."

### 휴지통 (11/04)
`trip.deleted_at`에 값이 있으면 휴지통이에요 (`db/16_trash.sql`). 휴지통 일정은 다른 API에 안 나와요 (없는 일정처럼 404).
- `DELETE /api/trips/{id}`: 지우지 않고 휴지통으로. 계정당 20개가 넘으면 가장 오래 전에 지운 것부터 영구 삭제. 응답은 그대로 `{ok:true}`
- `GET /api/trips/trash`: 최근에 지운 순 `Trip[]`, `deletedAt`(yyyy-MM-ddTHH:mm:ss) 있음
- `POST /api/trips/{id}/restore`: 원래 상태로 복원, 응답 `Trip`. 404 "휴지통에서 여행을 찾을 수 없어요." · 409 진행 중이던 여행인데 지금 다른 여행이 진행 중일 때
- `DELETE /api/trips/{id}/trash`: 영구 삭제 `{ok:true}`. 404 같은 문장
- `DELETE /api/trips/trash`: 휴지통 비우기 `{ok:true}`

---

### `DELETE /api/trips/{id}`
여행을 지워요. 일정·GPS·대화 기록도 함께 지워져요. · 로그인 필요 · 화면: trip/TripsView

**요청** 경로 `id` · **응답** `{ "ok": true }` · **오류** 404 "여행을 찾을 수 없어요."

### `POST /api/trips/{id}/start`
여행을 시작해요 (status → `ongoing`). · 로그인 필요 · 화면: trip/MainStartView, trip/TripDetailTodayView

**요청** 경로 `id`, 본문 없음

**응답** `Trip` (`status: "ongoing"`)

**오류** 404 "여행을 찾을 수 없어요." · 400 "여행 기간({시작} ~ {끝})에만 시작할 수 있어요." · 409 "이미 진행 중인 여행({이름})이 있어요. 그 여행을 먼저 마쳐 주세요."

### `POST /api/trips/{id}/finish`
여행을 마쳐요 (status → `done`). 진행 중이 아니어도 막지 않아요. · 로그인 필요 · 화면: live/LiveView

**요청** 경로 `id`, 본문 없음 · **응답** `Trip` (`status: "done"`) · **오류** 404 "여행을 찾을 수 없어요."

### `POST /api/trips/{id}/archive`
진행 중인 여행을 보관함으로 옮겨요 (지우지 않음, status → `planned`, `archived: true`). 다시 꺼낼 때는 `start`를 불러요. · 로그인 필요 · 화면: trip/TripDetailTodayView

**요청** 경로 `id`, 본문 없음 · **응답** `Trip` · **오류** 404 "여행을 찾을 수 없어요." · 400 "진행 중인 여행만 보관할 수 있어요."

### `POST /api/trips/{id}/stops`
일정 칸을 하나 추가해요. · 로그인 필요 · 화면: trip/PlanManualView, trip/PlanEditView

**요청** 경로 `id`. 본문은 Stop 모양: `day, name, lat, lng, time, stay` 필수, `placeId, category, address, fixed, mode, memo` 선택 (`state`는 무시되고 `todo`)

**응답** 추가 후 `Trip` 전체

**오류** 404 "여행을 찾을 수 없어요." · 400 "장소 이름을 확인해 주세요." · 400 "{이름}의 위치를 확인해 주세요." · 400 "{이름}의 날짜가 여행 기간 밖이에요." · 400 "{이름}의 시각을 HH:mm으로 적어 주세요." · 400 "{이름}의 머무는 시간은 0~720분이에요." · 400 "메모는 200자까지예요."

### `PUT /api/trips/{id}/stops/{stopId}`
일정 칸을 고쳐요. 이름·좌표·placeId는 못 바꿔요. · 로그인 필요 · 화면: live/PinEditView

**요청** 경로 `id`, `stopId`. 본문은 Stop 모양 중 아래만 읽어요.

| 필드 | 안 보내면(null) |
|---|---|
| day, time, stay, fixed, state | 원래 값 유지 |
| mode, memo | **`null`로 지워짐** (항상 보낸 값으로 덮어씀) |

> 주의: `mode`·`memo`를 유지하려면 원래 값을 같이 보내야 해요. `state`는 `todo / done / skipped`만 보내요.

**응답** 수정 후 `Trip` 전체

**오류** 404 "여행을 찾을 수 없어요." · 404 "일정을 찾을 수 없어요." · 일정 칸 검사 오류(위와 같음)

### `DELETE /api/trips/{id}/stops/{stopId}`
일정 칸을 지워요. · 로그인 필요 · 화면: trip/DeleteConfirmView

**요청** 경로 `id`, `stopId` · **응답** 삭제 후 `Trip` 전체 · **오류** 404 "여행을 찾을 수 없어요." · 404 "일정을 찾을 수 없어요."

### `PUT /api/trips/{id}/stops`
저장된 여행의 일정 칸을 한 번에 저장해요 (편집 화면에서 순서 바꾸기·한 칸 수정·빼기 후 "완료"). · 로그인 필요 · 화면: trip/PlanEditView · 11/04 추가

**요청** 경로 `id` 여행 번호. 본문은 **Stop 배열** (편집 후 남은 칸 전부, 모든 날)

| 규칙 | 설명 |
|---|---|
| 칸마다 `id` 필수 | 이 여행 칸 번호만. 새 칸 추가는 `POST /stops` |
| 목록에 없는 칸 | 지움 (`state: "skipped"` 칸은 여행 중 기록이라 보내지 않아도 남김) |
| 목록에 있는 칸 | `PUT /stops/{stopId}`와 같은 규칙으로 고침 (`mode`·`memo`는 보낸 값으로 덮어씀) |
| 순서 | 따로 저장하지 않아요. 상세는 `day → time` 순이라 **바꾼 순서대로 `time`을 채워서** 보내요 (화면은 `/plans/check`로 시각을 채운 뒤 보냄) |

하나라도 실패하면 지운 칸까지 전부 되돌려요 (`@Transactional`).

**응답** 저장 후 `Trip` 전체

**오류** 404 "여행을 찾을 수 없어요." · 400 "저장할 일정이 없어요." · 400 "이 여행의 일정만 보낼 수 있어요." · 일정 칸 검사 오류([일정 칸 추가](#post-apitripsidstops) 참고)

### `GET /api/trips/{id}/chats`
이 여행의 대화 기록 (AI 계획 대화 + 여행 중 대화, 시간순). · 로그인 필요 · 화면: plan/PlanChatView, after/RetroView

**요청** 경로 `id`

**응답**
```json
[ { "role": "me", "text": "근처 카페 추천해 줘", "at": "2026-10-20T14:02" } ]
```
`role`은 `me`(사용자) / `ai`, `text`는 2000자까지, `at`은 `yyyy-MM-ddTHH:mm`.

**오류** 404 "여행을 찾을 수 없어요."

### `POST /api/trips/{id}/chats`
대화 기록 여러 줄을 저장해요. · 로그인 필요 · 화면: plan/PlanChatView, live/LiveView

**요청** 경로 `id`. 본문은 **배열**

| 필드 | 타입 | 필수 | 설명 |
|---|---|---|---|
| role | string | 필수 | `me` / `ai`. 다른 값이면 그 줄은 건너뜀 |
| text | string | 필수 | 비어 있으면 건너뜀. 2000자 넘으면 잘라 저장 |
| at | string | | `yyyy-MM-ddTHH:mm` 또는 `yyyy-MM-ddTHH:mm:ss`. 형식이 다르거나 없으면 저장하는 지금 시각 |

**응답** `{ "ok": true }` · **오류** 404 "여행을 찾을 수 없어요."

### `POST /api/plans/check?day=1`
하루 일정을 점검해요 (실제 이동시간·영업시간·휴무·고정 일정 여유). · 로그인 필요 · 화면: trip/PlanCheckView

**요청** 쿼리 `day`(number, 기본 1). 본문은 Trip 모양(초안 또는 저장된 여행).

| 필드 | 필수 | 설명 |
|---|---|---|
| startDate | 필수 | 점검 날짜 = startDate + (day−1) |
| transports | | 비어 있으면 `["subway","bus","walk"]` |
| stops[] | 필수 | 그날(`day`) 칸만 **보낸 순서대로** 계산. 읽는 키: `id, day, placeId, name, category, lat, lng, time, stay, fixed, mode`. `time`이 `null`이면 앞 일정에 이어서 서버가 정함. `stay`는 필수 |

**응답**

| 필드 | 타입 | 설명 |
|---|---|---|
| day | number | 점검한 날 |
| date | string | 그 날짜 |
| ok | boolean | 이동·영업시간·휴무 검사 모두 통과 |
| fixed | object (null 가능) | 그날 첫 고정 일정 `{name, time, arrive, slack}`. `slack`은 여유(분, 음수=지각). **키 이름이 `slack`** |
| slackMin | number (null 가능) | `fixed.slack`과 같은 값. 고정 일정이 없으면 `null` |
| finalArrive | string (null 가능) | 마지막 장소 예상 도착. 그날 칸이 없으면 `null` |
| checks | object | `{ move, hours, closed }` 모두 boolean (지각 없음 / 영업시간 OK / 휴무 아님) |
| stops[] | object[] | 그날 칸, 보낸 순서. 보낸 값 + 아래 |
| stops[].time | string | 계획 시각 (비어 있었으면 서버가 채운 값) |
| stops[].arrive | string | 예상 도착 `HH:mm` |
| stops[].issue | string (null 가능) | 문제 한 줄: "계획보다 N분 늦게 도착해요", "이날 휴무예요 (...)", "HH:mm에는 영업 시간이 아니에요", "22:00에 문을 닫아 N분밖에 못 머물러요", "이미 지난 시각이에요 (지금 HH:mm)" |
| stops[].leg | object (null 가능) | 앞 장소에서 오는 구간 (Leg에서 `coords` 뺀 모양). 첫 칸은 `null` |
| stops[].hoursUnknown | boolean | 영업시간 정보가 없으면 `true` ("영업시간 확인 전" 안내용, 문제 줄·`ok`는 안 바뀜). DB에 없는 장소(`placeId` 없음, 카카오 검색 등)도 `true`. 휴무인 날·늘 열린 곳(이름에 공원·거리·골목·마을·광장·한강·산책·둘레길·숲·나들길, 천·강으로 끝남, 관광지(`kind` tour)면 산으로 끝남)·숙소·고정 일정은 `false` (11/15) |
| stops[].naverUrl | string | 네이버 지도 주소: 장소 `map_url`, 없으면(DB에 없는 장소 포함) 이름·주소 검색 링크 (11/15) |
| legs | Leg[] | 구간 목록 (칸 수 − 1개, `coords` 포함) |

```json
{ "day": 1, "date": "2026-10-20", "ok": false,
  "fixed": { "name": "세종문화회관", "time": "19:00", "arrive": "19:12", "slack": -12 }, "slackMin": -12, "finalArrive": "19:12",
  "checks": { "move": false, "hours": true, "closed": true },
  "stops": [ { "id": null, "day": 1, "placeId": "e70caff5-...", "name": "경복궁", "category": "관광지", "lat": 37.5796, "lng": 126.977,
               "time": "10:00", "stay": 90, "fixed": false, "mode": null, "arrive": "10:00", "issue": null, "leg": null } ],
  "legs": [ { "minutes": 18, "meters": 2100, "mode": "transit", "source": "tmap", "detail": "버스 ...", "coords": [[37.57,126.97],[37.56,126.98]] } ] }
```

**오류** 400 "검증할 일정이 없어요."

### `GET /api/places/search`
이름·분류로 우리 DB 장소를 검색해요. · 로그인 필요 · 화면: plan/PlaceSearchView, trip/PlanManualView

**요청** 쿼리

| 이름 | 타입 | 필수 | 설명 |
|---|---|---|---|
| q | string | 필수 | 검색어 1~40자. 이름 또는 분류에 들어간 곳 ("분식집" → "분식") |
| lat, lng | number | | 주면 가까운 순 + `distance` 계산, 없으면 리뷰 많은 순 |

**응답** 장소 카드 배열 (최대 20개). `distance`는 lat·lng를 줬을 때만 있음

**오류** 400 "q 값이 필요해요." · 400 "검색어를 1~40자로 입력해 주세요."

### `GET /api/places/nearby`
지도에서 누른 곳 근처 장소. · 로그인 필요 · 화면: trip/PlanManualView

**요청** 쿼리

| 이름 | 타입 | 필수 | 설명 |
|---|---|---|---|
| lat, lng | number | 필수 | 기준 좌표 |
| radius | number | | 반경(m), 기본 200. 50~2000으로 잘림 |

**응답** 장소 카드 배열, 거리순 최대 10개 (`distance` 항상 있음)

**오류** 400 "lat 값이 필요해요." · 400 "lng 값이 필요해요."

### `GET /api/places/photos`
장소들의 사진 주소와 출처예요. 파일을 저장하지 않아요. DB 사진이 있으면 그것, 없으면 카카오 블로그 검색에서 제목에 가게 이름이 있는 글의 썸네일. 못 찾은 곳은 응답에서 빠져요. · 로그인 필요 · 화면: trip/PopularPlaces

**요청** `?ids=naver-1,naver-2` (한 번에 12곳까지) · **응답** `[{ "placeId": "naver-1", "imageUrl": "https://...", "siteName": "블로그 이름", "linkUrl": "https://..." }]` (DB 사진이면 siteName·linkUrl은 `null`)

### `GET /api/places/popular`
요즘 인기 장소예요. 신규 회원에게도 똑같이 보여요 (내 기록이 없으면 취향 반영만 빠짐). · 로그인 필요 · 화면: trip/MainView (11/03 추가)

**요청** 주소 뒤 `?lat=37.5&lng=127.0&limit=6&radius=800` (모두 선택)
- `lat`·`lng`가 없으면 서울 시범 지역 전체에서 골라요
- `radius`(200~5000m)를 주면 그 반경만, 없으면 3km → 인기 기록이 모자라면 5km → 그래도 모자라면 시범 지역 전체로 넓혀요
- `limit` 기본 6, 최대 20

**고르는 기준**
- 점수: 다른 회원들의 최근 30일(앞으로 30일 계획 포함) 일정 칸. 다녀옴 1점, 계획 0.3점, 뺌 0점, 최근 7일 여행은 2배. 같으면 보정 평점 순
- 빼는 곳: 평점 3.0 미만, 숙박, 오늘 쉬는 곳, 내가 최근 30일 안에 다녀온 곳
- 같은 분류("카페,디저트")는 2개까지, 같은 묶음(카페/식당/술집)은 절반까지

**응답**
```json
{
  "scope": "near",
  "places": [
    { "place": { /* 장소 카드 (distance 포함) */ }, "visitors": 12, "reason": "최근 한 달 12명이 다녀갔어요" },
    { "place": { /* … */ }, "visitors": null, "reason": "★4.6 · 리뷰 1,234" }
  ]
}
```
`scope`: `near`(기준점 반경) / `wide`(5km로 넓힘) / `seoul`(시범 지역 전체). `visitors`는 5명 이상일 때만 숫자예요(개인정보).

**오류** 401 "로그인이 필요해요."

### `GET /api/places/areas`
여행 정보의 "어디로 가요?"에서 서울 구·동을 이름으로 찾아요. 우리 장소 DB는 주소가 도로명이라 동 이름으로 못 찾아서 카카오 로컬에 물어봐요 (결과는 저장 안 함). · 로그인 필요 · 화면: plan/PlaceSearchView `?mode=area` (11/03 추가)

**요청** 쿼리 `q` (1~40자)

카카오 주소 검색에서 **지역(REGION)이면서 서울**인 것만 골라요. 3개보다 적으면 키워드 검색(서울시청 20km 안, 주소가 서울)으로 보충해요 → "홍대"처럼 동 이름이 아닌 동네도 역·장소 위치로 나와요.

**응답** 최대 10개
```json
[ { "name": "성수동1가", "fullName": "서울 성동구 성수동1가", "type": "dong", "lat": 37.54, "lng": 127.05 },
  { "name": "성동구", "fullName": "서울 성동구", "type": "gu", "lat": 37.56, "lng": 127.03 } ]
```
| 필드 | 설명 |
|---|---|
| type | `gu` 구 / `dong` 동 / `spot` 동네·역 (키워드로 찾은 것) |
| lat, lng | 중심 좌표 |

**오류** 400 "검색어를 1~40자로 입력해 주세요." · 502 "카카오 로컬 …" (키 거절·연결 실패) · 503 "위치 검색 키(KAKAO_REST_API_KEY)가 설정되지 않았어요."

### `GET /api/places/locations`
여행 정보의 "어디서 출발해요?"에서 역·출구·건물·가게·주소를 찾아요 (카카오). · 로그인 필요 · 화면: plan/PlaceSearchView `?mode=origin` (11/03 추가), `?mode=fixed` 꼭 지킬 시간의 예약한 곳 찾기 (11/04 추가, 고른 여행 지역의 좌표를 `lat`·`lng`로 보내 거리를 보여 줌)

**요청** 쿼리 `q` (1~40자), `lat`·`lng` (없어도 됨, 있으면 `distance`가 붙음)

키워드 검색(최대 15개) → 결과가 없으면 주소 검색("천호대로 1005" 같은 도로명 주소). 서울만으로 거르지 않아요 (서울 밖에서 출발할 수 있으니까).

**응답**
```json
[ { "name": "천호역 5호선", "address": "서울 강동구 천호대로 1005", "category": "지하철역", "lat": 37.538, "lng": 127.123, "distance": 420 } ]
```
| 필드 | 설명 |
|---|---|
| address | 도로명 주소, 없으면 지번 주소 |
| category | 카카오 분류의 마지막 칸 (예: 지하철역). 주소 검색으로 찾았으면 `주소` |
| distance | 내 위치에서 거리(m). `lat`·`lng`를 안 보냈으면 키 없음 |

**오류** `/areas`와 같아요

### `GET /api/places/locations/here`
"현재 위치에서 출발": 내 좌표의 건물 이름·주소를 줘요 (카카오 좌표→주소). · 로그인 필요 · 화면: plan/PlaceSearchView `?mode=origin` (11/03 추가)

**요청** 쿼리 `lat`, `lng` (필수)

**응답** `{ "name": "현대백화점 천호점", "address": "서울 강동구 천호대로 1005", "category": "현재 위치", "lat": 37.538, "lng": 127.123 }` (건물 이름이 없으면 `name`도 주소)

**오류** 404 "이 위치의 주소를 찾지 못했어요." · 502·503 `/areas`와 같아요

### `GET /api/places/locations/stays`
숙소 위치 찍기에서 숙소만 찾아요 (카카오 로컬, 숙박 분류 `AD5`). `/locations`는 역·학교·영화관까지 섞여 나와서 따로 만들었어요. 저장하지 않아요. · 로그인 필요 · 화면: plan/StayPinView (11/08 추가)

**요청** 쿼리 `q` (1~40자)

키워드 검색 + 숙박 분류만(최대 15개) → 결과가 없으면 주소 검색 (주소를 친 경우)

**응답**
```json
[ { "name": "OO호텔 홍대", "address": "서울 마포구 …", "category": "호텔", "lat": 37.55, "lng": 126.92 } ]
```
| 필드 | 설명 |
|---|---|
| address | 도로명 주소, 없으면 지번 주소 |
| category | 카카오 분류의 마지막 칸 (예: 호텔, 모텔, 게스트하우스). 주소 검색으로 찾았으면 `주소` |

`distance`는 없어요.

**오류** `/areas`와 같아요

### `GET /api/places/locations/hubs`
"어디서 출발해요?" 추천이에요. 좌표 근처 지하철역 최대 4곳(3km 안)과 가까운 구청(10km 안)·시청(20km 안) 1곳씩을 가까운 순으로 줘요 (카카오 로컬). 좌표는 카카오에만 보내요. 저장하지 않아요. · 로그인 필요 · 화면: plan/PlaceSearchView `?mode=origin` (11/04 추가)

**요청** 쿼리 `lat`, `lng` (필수)

**응답** `[{ "name": "문래역 2호선", "address": "서울 영등포구 당산로 28", "category": "수도권2호선", "lat": 37.518, "lng": 126.894, "distance": 450 }]`. `category`는 지하철 노선 이름 또는 `구청`·`시청`, `distance`는 m

**오류** 502·503 `/areas`와 같아요

### `GET /api/places/{id}`
장소 상세 (영업시간·리뷰). · 로그인 필요 · 화면: trip/PlaceView (일정 칸의 `placeId`로 이동)

**요청** 경로 `id`(string) 장소 id

**응답** 장소 카드(`distance` 없음) + 아래

| 필드 | 타입 | 설명 |
|---|---|---|
| tel | string (null 가능) | 전화번호 |
| imageUrl | string (null 가능) | 사진 주소 (`http://`는 `https://`로 바꿈) |
| useTime | string (null 가능) | 영업시간 원문 |
| restDate | string (null 가능) | 휴무 원문 |
| hours | object[] | 요일별 영업시간 `{day, text, today}`. `day`는 `월`~`일` 또는 `매일`. 정보 없으면 `[]` |
| openNow | boolean (null 가능) | 지금 영업 중. 오늘 휴무면 `false`, 정보 없으면 `null` |
| amenities | string[] | 편의시설 (없으면 `[]`) |
| reviews | string[] | 리뷰 본문, 긴 순 최대 10개 |

**오류** 404 "장소를 찾을 수 없어요."

---

## ③ AI 일정 (plan)

**Gemini를 부르는 API 공통 오류:** 503 "Gemini 키가 없어요. 환경변수 GEMINI_API_KEY를 확인해 주세요." · 503 "Gemini 사용량이 몰려 잠시 응답하지 않아요. 1~2분 뒤 다시 시도해 주세요." · 504 "Gemini가 응답하지 않아요(시간 초과). 1~2분 뒤 다시 시도해 주세요." (한 번 묻는 데 25초까지 기다리고, 시간 초과는 다른 모델로 다시 묻지 않음 — 11/03) · 502 "Gemini 오류 {상태}: {내용}" · 502 "Gemini 응답이 비어 있어요." · 502 "Gemini 답을 읽지 못했어요. 다시 시도해 주세요." (JSON으로 받을 때만)

### `POST /api/plans/chat`
사용자 말을 여행 조건으로 정리해요 (Gemini). · 로그인 필요 · 화면: plan/PlanChatView

**요청**

| 필드 | 타입 | 필수 | 설명 |
|---|---|---|---|
| message | string | 필수 | 사용자 말 1~300자 |
| conditions | object (null 가능) | | 지금까지의 조건. 처음이면 `null`. 보낸 키는 남고 Gemini가 새로 뽑은 값만 덮어씀 |

**응답**
```json
{ "reply": "10월 20일 종로 하루 여행으로 정리했어요. 맞나요?",
  "conditions": { "title": "종로 하루", "region": "서울 종로", "startDate": "2026-10-20", "endDate": "2026-10-20", "people": 2,
                  "transports": ["subway","bus","walk"], "mustVisit": ["경복궁"], "fixed": [{ "name": "세종문화회관", "time": "19:00" }], "style": "여유롭게" } }
```

| 필드 | 설명 |
|---|---|
| reply | AI 답 (없으면 "조건을 정리했어요. 확인해 주세요.") |
| conditions.region | 지역. "내 위치·여기·근처"라고 하면 `"내 위치"` |
| conditions.startDate / endDate | 없으면 오늘 / startDate |
| conditions.people | 없으면 1 |
| conditions.transports | 없으면 `["subway","bus","walk"]` |
| conditions.mustVisit | 꼭 갈 곳 이름. **새로 말한 것을 기존 목록에 더함** (11/03, 빼기는 화면 조건 카드의 ×) |
| conditions.fixed | 시간이 정해진 일정 `[{name, time, day}]`. 이름이 같은 건 빼고 더함. `day`는 며칠째(1부터, 없으면 1일차, 11/04). 일정 만들기는 그 날·시각에 넣고 AI가 날을 틀려도 서버가 다시 맞춤 |
| conditions.kinds / tags | (11/03) 말에서 나온 장소 종류·분위기 코드를 더함 ("웨이팅 싫어" → `no_wait`, "전시도 보고 싶어" → `culture`). 정해진 코드 밖 값은 버림 |
| conditions.areaLat·areaLng·areaType | 말로 다른 지역을 말하면 `null`로 지움 (화면에서 고른 지역 좌표와 안 맞아서 → 지역 이름으로 후보). "성수동"처럼 같은 지역을 줄여 말한 건 그대로 |
| conditions.style | 여행 스타일 한 줄 |
| conditions.wishVisit | (11/04) 가능하면 갈 곳 이름. "가능하면·되면·시간 남으면"이거나 애매하면 여기, "꼭·반드시"면 `mustVisit`. 새로 말한 쪽으로 옮김(두 목록에 같이 안 있음) |
| conditions.avoidVisit | (11/04) 피하고 싶은 곳 이름 ("롯데월드는 가 봐서 빼 줘"). 갈 곳 목록에서 빼고, 일정 만들 때 이름이 맞는 후보를 뺌 |
| conditions.mustKinds / avoidKinds | (11/04) 꼭 넣을 종류 코드("선물 사기는 꼭" → `shop`, `kinds`에도 더함) / 빼 달라는 종류 코드("카페는 별로 안 가고 싶어" → `cafe`, `kinds`·`mustKinds`에서 뺌, `kinds`는 하나 이상 남김) |
| conditions.finish | (11/04) 여행이 끝나는 곳·도착 시각 `{name, time}` ("KTX 19시 광명역" → `{광명역, 18:30}`). `fixed`에 같은 이름이 있으면 뺌 |
| conditions.maxWalkMin | (11/04) 한 번에 걷는 분 상한 ("오래 걷기 싫어" → 15). 5~60 |
| conditions.asked | (11/04) 이미 물어본 질문 키 `visit`·`avoid`·`time`. 화면은 받은 그대로 다음 요청에 보내면 돼요 (없으면 `visit`만 물어본 걸로 봄) |
| question | (11/04) 서버가 고른 다음 질문. 안 물어봤고 답도 없는 것 중 앞에서부터: 꼭/가능하면 갈 곳 → 피하고 싶은 것 → 시간이 정해진 일정. 다 끝나면 "더 말할 게 없으면 '이대로 일정 만들기'를 눌러 주세요." |
| conditions.needs | (11/04) 칩(kinds·tags)으로 못 담는 장소 요청 `["4명이 앉을 자리", "주차되는 곳"]`. 새로 말한 것을 더함, **3개·20자까지**. 일정 만들기가 후보 리뷰로 확인해요 |

말에서 조건을 하나도 못 뽑으면(인사·날씨 등) `reply`는 늘 "여행 조건으로 담을 말을 찾지 못했어요. …"이고 `question`은 방금 물은 질문(답이 이미 있으면 다음 질문)이에요. `finish`를 새로 말하면 `reply` 끝에 "광명역에 18:30까지 가려면 마지막 일정은 17:40쯤 끝나야 해요 (이동 약 40분)."을 서버가 경로로 계산해 붙여요 (지역을 안 골랐으면 안내만).

`title·region·mustVisit·fixed·style·needs`은 Gemini가 말하지 않으면 키가 없을 수 있어요.

**오류** 400 "메시지를 1~300자로 입력해 주세요." · Gemini 공통 오류

### `POST /api/plans/capture`
예약 확인 화면 캡처를 읽어 고정 일정 후보로 돌려줘요 (Gemini가 사진을 읽음, OCR). **저장하지 않아요** — 화면에서 사용자가 확인·수정한 뒤 고정 일정으로 넣어요. · 로그인 필요 · 화면: plan/ReserveCaptureView

**요청** `multipart/form-data`, 파일 칸 이름 `image` (PNG·JPG·WEBP, 5MB까지)

**응답**
```json
{ "name": "잔나비 콘서트", "date": "2026-10-24", "time": "18:00", "placeId": null, "address": "서울 송파구 올림픽로 25", "lat": null, "lng": null }
```

| 필드 | 설명 |
|---|---|
| name | 장소·공연 이름 |
| date, time | `yyyy-MM-dd`, `HH:mm`. 형식이 틀리거나 안 보이면 `null` |
| placeId, lat, lng | 이름으로 우리 DB(없으면 TourAPI·카카오)에서 찾은 장소. 못 찾으면 `null` |
| address | 사진의 주소, 없으면 찾은 장소 주소 |

> 예약 번호·전화번호·이름·결제 정보는 Gemini에게 읽지 말라고 하고 받지도 않아요. 사진은 서버에 남기지 않아요.

**오류** 400 "사진을 올려 주세요." · 400 "사진은 5MB까지예요." · 400 "PNG·JPG 사진만 올릴 수 있어요." · 422 "예약 정보를 읽지 못했어요. 장소 이름과 시간이 보이게 다시 찍어 주세요." · Gemini 공통 오류

### `POST /api/plans/capture/stay`
숙소 예약 확정 화면 캡처를 읽어 숙소 후보로 돌려줘요 (Gemini OCR). 주소로, 없으면 숙소 이름으로 카카오에서 위치를 찾아요. **저장하지 않아요** — 화면에서 확인·수정한 뒤 숙소로 담아요. · 로그인 필요 · 화면: plan/StayPinView (11/03 추가)

**요청** `multipart/form-data`, 파일 칸 이름 `image` (PNG·JPG·WEBP, 5MB까지)

**응답**
```json
{ "name": "신라스테이 광화문", "address": "서울 종로구 삼봉로 71", "checkInDate": "2026-11-14", "checkInTime": "15:00",
  "checkOutDate": "2026-11-15", "checkOutTime": "11:00", "lat": 37.5718, "lng": 126.9801 }
```

| 필드 | 설명 |
|---|---|
| checkInDate, checkOutDate | `yyyy-MM-dd`. 형식이 틀리거나 안 보이면 `null` |
| checkInTime, checkOutTime | `HH:mm`. 안 보이면 `null` (화면은 15:00 · 11:00으로 채움) |
| address | 사진의 주소, 없으면 찾은 위치의 주소 |
| lat, lng | 카카오 위치 검색 첫 결과 (주소 → 이름 순). 못 찾으면 `null` → 화면에서 지도를 눌러 정함 |

> 예약 번호·예약자 이름·전화번호·결제 정보는 Gemini에게 읽지 말라고 하고 받지도 않아요. 사진은 서버에 남기지 않아요.

**오류** 400 "사진을 올려 주세요." · 400 "사진은 5MB까지예요." · 400 "PNG·JPG 사진만 올릴 수 있어요." · 422 "숙소 예약 정보를 읽지 못했어요. 숙소 이름과 체크인 날짜가 보이게 다시 찍어 주세요." · Gemini 공통 오류

### `POST /api/plans/capture/receipt`
여행 중 영수증 사진을 읽어 결제 후보로 돌려줘요 (Gemini OCR, ③). **저장하지 않아요** — ⑤ 결제 메모 화면에서 사용자가 확인·수정한 뒤 `payment`(source `capture`)로 저장해요. 가게 찾기는 예약 캡처와 같아요 (주소 근처 같은 이름 지점 → 이름을 못 찾고 문구뿐이면 주소 30m 안 DB 가게 → DB 정식 이름). · 로그인 필요 · 화면: after/PayMemoView (⑤가 연결) · 11/12 추가, 확인 필요

**요청** `multipart/form-data`, 파일 칸 이름 `image` (PNG·JPG·WEBP, 5MB까지)

**응답**
```json
{ "storeName": "산청숯불가든 을지로", "paidAt": "2026-11-14 20:52", "totalAmount": 150000, "address": "서울 중구 을지로 114-6 1층",
  "placeId": "naver-1850187827", "lat": 37.5658, "lng": 126.9906, "checkNeeded": false, "note": null }
```

| 필드 | 설명 |
|---|---|
| storeName | 가게 이름 (DB에서 찾으면 DB 정식 이름) |
| paidAt | `yyyy-MM-dd HH:mm`. 날짜나 시각을 못 읽으면 `null` |
| totalAmount | 합계(결제 금액, 할인 뒤) 원. 숫자가 아니거나 1원~1천만 원 밖이면 `null` |
| placeId, lat, lng | 우리 DB 장소. DB에 없으면 `placeId` `null`, 주소가 있으면 주소 좌표만 |
| checkNeeded | `true`면 화면에서 꼭 확인 (금액·시각을 못 읽었거나, 품목을 더한 값이 합계와 다름) |
| note | `checkNeeded` 이유 한 줄 (예: "품목을 더한 값과 합계가 달라요 · 금액을 확인해 주세요") |

> 카드번호·승인번호·가맹점번호·사업자번호·전화번호·사람 이름은 Gemini에게 읽지 말라고 하고 받지도 않아요. 사진은 서버에 남기지 않아요.

**오류** 400 "사진을 올려 주세요." · 400 "사진은 5MB까지예요." · 400 "PNG·JPG 사진만 올릴 수 있어요." · 422 "영수증을 읽지 못했어요. 가게 이름과 합계 금액이 보이게 다시 찍어 주세요." · Gemini 공통 오류

### `GET /api/plans/places`
직접 고르기 지도에 보여 줄 장소예요. 기준점 3km 안, 종류별 평점 순. · 로그인 필요 · 화면: trip/PlanManualView

**요청** `?lat=37.55&lng=126.92&kind=food` (`food`·`cafe`·`bar`·`culture`·`tour`) · **응답** 장소 카드 배열 (`tour`는 모자라면 카카오 관광명소로 보충: id가 `kakao-이름`이라 저장할 때 장소 연결 없이 이름·좌표만 남음)

### `GET /api/plans/links/recommended`
"가고 싶은 곳" 추천 게시물이에요. `backend/src/main/resources/plan/recommended-links.json` 파일 내용을 그대로 돌려줘요 (새 테이블 없음). 파일이 `[]`이면 화면은 이 칸을 숨겨요. · 로그인 필요 · 화면: plan/PlanAiView · 11/04 추가

**파일·응답 모양** `[{ "platform": "instagram", "title": "문래동 맛집 모음", "area": "문래동", "url": "https://www.instagram.com/p/코드/", "imageUrl": null }]`. `platform`은 `instagram`·`youtube`·`threads`. 지금 장소 찾기는 인스타 링크만 되어서, 다른 플랫폼 칸은 눌러도 새 창으로 열리기만 해요. 실제로 있는 공개 게시물만 넣어요

### `GET /api/plans/areas`
"어디로 가요?" 추천 지역이에요. 우리 장소 DB(`retrip_place`)를 구·종류별로 세어 종류마다 리뷰 수가 많은 순으로 구 전부를 돌려줘요. · 로그인 필요 · 화면: plan/PlanAiView · 11/04 추가

**응답** 배열 `[{ "kind": "cafe", "name": "마포구", "placeCount": 112, "reviewCount": 290743, "lat": 37.55, "lng": 126.92, "imageUrl": null }]`. `kind`는 `cafe`·`food`·`bar`·`tour`(문화시설 포함), `imageUrl`은 리뷰가 많은 장소의 사진, 없으면 `null`

인스타 게시물·릴스 링크의 글에서 장소 이름을 뽑아 실제 장소로 찾아 줘요. **저장하지 않아요** — 화면에서 고른 곳의 이름을 조건의 `mustVisit`에 넣어요. · 로그인 필요 · 화면: plan/PlanAiView (WishLinks) (11/04 추가)

**요청**
```json
{ "url": "https://www.instagram.com/reel/C9x2abc/", "caption": "📍대림창고 분위기 최고 #어니언" }
```

| 필드 | 설명 |
|---|---|
| url | 필수. `instagram.com`의 `/p/`·`/reel/`·`/reels/`·`/tv/` 주소만 |
| caption | 선택. 사용자가 복사한 게시물 글 (2200자까지). 공개 페이지를 읽지 못해도 이 글로 찾아요 |

**응답**
```json
{ "source": "caption", "places": [ { "id": "naver-123", "name": "대림창고", "category": "카페", "address": "서울 성동구 …", "lat": 37.54, "lng": 127.05, "rating": 4.5, "reviewCount": 100, "naverUrl": "https://map.naver.com/…" } ], "missed": [] }
```

| 필드 | 설명 |
|---|---|
| source | `page`(인스타 공개 페이지의 글을 읽음) · `caption`(붙여 넣은 글만 씀) |
| places | 장소 카드 목록. 이름으로 우리 DB → TourAPI → 카카오 순으로 찾아요. DB에 없는 곳은 `id`가 `null`. 찾지 못했으면 `[]` |
| missed | 글에서 뽑았지만 장소를 찾지 못한 이름 |

> 공개 페이지를 GET 한 번만 부르고(로그인·크롤링 없음, 리다이렉트 안 따라감) `og:description`·`og:title`의 게시물 글만 읽어요. Gemini에는 이메일·계정(@)·전화번호·URL을 지운 글만 보내요 (좌표·회원 정보 없음). Gemini 키가 없거나 실패하면 규칙(📍·위치: 표시, 해시태그)으로 찾아요. 그래서 Gemini 공통 오류는 나지 않아요. Gemini가 고른 이름은 글에 실제로 있는지 서버가 다시 확인하고, 장소 `id`는 서버가 찾아서 붙여요.

**오류** 400 "인스타그램 게시물·릴스 링크만 찾을 수 있어요." · 400 "게시물 글은 2200자까지 붙여 넣을 수 있어요." · 422 "인스타에서 글을 읽지 못했어요. 게시물 글을 복사해 같이 붙여 넣어 주세요."

### `POST /api/plans/dong-types`
요청 `[{code, geometry(GeoJSON 글자)}]` (한 구의 행정동 전부) → 응답 `[{code, food, cafe, tour, type}]`. `retrip_place`를 ST_Within으로 세어서 입지계수(동의 종류 비율 / 서울 전체의 종류 비율) 기준: 카페·볼거리는 1.2 이상 + 그 종류 수가 구 안 상위 30%, 맛집은 1.05 이상이거나 구 안 상위 20% + 100곳 이상. 여러 개 맞으면 입지계수가 큰 쪽이 `type`. 세 종류 합이 10곳 미만이거나 1.2 넘는 게 없으면 `type` 없음. tour = 관광지·문화시설. 로그인 필요.

---

### `POST /api/plans/route-options`
요청은 route-order와 같고 `transports`를 더 받아요 → 응답 `{currentMinutes, options: [{order, minutes, meters}]}` (시간 짧은 순, 최대 5개). `minutes`는 거리로 잰 어림값(외부 길찾기 안 부름). 지키는 규칙은 route-order와 같아요. 옮길 칸이 9곳 이상이면 가장 짧은 순서 하나만.

---

### `POST /api/plans/route-order`
요청 `{stops: Stop[](시각 순), date, startLat, startLng}` → 응답 `{order: number[](자리마다 원래 번호), beforeMeters, afterMeters}`. 저장 안 함 · 로그인 필요. 시간 고정·숙소는 제자리, 식사는 점심 11:30~13:30·저녁 17:30~19:30 안에서, 술집은 17:30부터, 그 시각에 영업하는 곳만. · 오류 400 "일정이 없어요."

---

### `POST /api/plans/generate`
조건으로 일정 초안을 만들어요. 저장은 안 해요. · 로그인 필요 · 화면: plan/GeneratingView → trip/PlanCheckView

**요청**

| 필드 | 타입 | 필수 | 설명 |
|---|---|---|---|
| conditions | object | 필수 | 읽는 키: `title`(기본 "새 여행"), `startDate`(기본 오늘), `endDate`(기본 startDate), `people`(기본 1), `transports`, `region`, `mustVisit`, `fixed`(AI 실패 때만). 11/03 추가(여행 정보 화면이 채움): `kinds`(food·cafe·bar·tour·culture·shop, 없으면 food·cafe) · `tags`(mood·quiet·value·no_wait·solo) · `areaLat`·`areaLng`·`areaType`(gu·dong·spot) · `originName`·`originLat`·`originLng` · `stays`[{name, address, lat, lng, checkInDate, checkInTime, checkOutDate, checkOutTime}]. 11/04 추가: `needs`(칩에 없는 장소 요청, 3개까지 확인 — 아래 "리뷰로 확인") · `wishVisit` · `mustKinds` · `avoidKinds` · `avoidVisit` · `finish` · `maxWalkMin` (아래 "꼭·가능하면·제한") |
| messages | string[] | | 사용자가 한 말 목록 (Gemini 참고용) |
| conditions.keptStops | Stop[] | | 직접 고르기에서 담은 곳 (11/04). 순서·시각 그대로 두고 빈 시간만 채워요. 후보에서는 빠지고, 담은 식사가 있는 시간대엔 식사를 또 안 넣어요 |
| conditions.startTime, endTime | string | | 하루 시작·끝 `HH:mm` (11/04). 있으면 첫 칸이 시작 시각, 마지막 칸이 끝 시각 안에 끝나고, 식사 칸은 점심 11:30~13:30·저녁 17:30~19:30에만 시작. 없으면 예전처럼 정해 둔 칸 |
| conditions.companion | string | | 누구랑 (11/06): `혼자`·`친구`·`연인`·`가족`·`아이와`·`워크숍`. 시작·끝 시간이 있을 때 칸마다 머무는 분을 바꿈(워크숍 밥 +30·카페 +20, 친구 밥·카페 +10, 연인 카페 +20·밥 +10, 가족 밥 +10, 아이와 −10, 혼자 밥 −20·카페 −10, 40분 아래로는 안 줄임). "어디 위주로"에서 고른 맛집·카페는 +15. 워크숍은 needs에 "4명 이상 앉을 단체석", 아이와는 "아이와 가기 좋은 곳", 연인은 tags에 `mood`를 더함 |
| lat, lng | number | | 지금 GPS. region이 "내 위치·여기·근처"이거나 비어 있으면 그 주변 2km에서 후보를 고름 |

**응답**

| 필드 | 설명 |
|---|---|
| title | 여행 이름 (Gemini가 다시 지으면 그 이름, 60자까지) |
| startDate, endDate, people | 조건 값 |
| transports | 조건의 수단. **조건에 없으면 `[]`** (그대로 저장하면 400) |
| stops | 초안 `Stop[]` (`day → time` 순). `id`·`tripId`·`mode`·`arrivedAt`·`departedAt`는 `null`. `memo`는 고른 이유 · 리뷰 근거 (예: "조용한 동네 카페 · 조용해요 · 리뷰 10개 중 4개", 없으면 `null`, 200자까지 — 저장하면 그대로 칸 메모로 남음), `state`는 `"todo"`, `stay` 10~600, DB 밖 장소면 `placeId`가 `null` |
| notes | 안내 문구 `[{text, url}]` (없으면 `[]`). 예: "{이름}의 위치를 찾지 못해 뺐어요", "AI 연결이 안 돼서 고른 종류·평점·거리로 일정을 짰어요 (...)", "AI가 고른 2곳이 고른 종류·영업시간과 맞지 않아 평점·거리로 다시 골랐어요", "고른 지역 근처에서 쇼핑 장소를 찾지 못해 일정에 못 넣었어요", "'4명이 앉을 자리' 리뷰 확인: 맞는 곳 2곳(…) · 뺀 곳 1곳(…(\"자리가 좁아요\"))" (11/04). `url`은 네이버 지도 검색 링크, AI 실패 안내는 `null` |
| missed | 꼭 갈 곳(`mustVisit`)인데 일정에 못 넣은 곳. 장소 카드 목록(못 찾은 곳은 `name`만), 없으면 `[]` (11/04) |

**오류** 400 "여행 조건이 없어요." · 422 "내 위치를 받지 못했어요. 브라우저 위치 권한을 허용하거나 지역 이름을 말해 주세요." · 422 "일정에 넣을 장소를 찾지 못했어요. 가고 싶은 곳을 조금 더 자세히 말해 주세요."

> 꼭 갈 곳·시간 고정 일정 (11/03): Gemini 답에 빠졌으면 서버가 더함 (고정은 그 시각, 꼭 갈 곳은 10:00부터 2시간 간격으로 고정 일정과 안 겹치는 시각).
>
> 칩 반영 (11/03): **고른 칩은 서버가 지키고, Gemini는 칸 안에서 고르기·이유만** 맡아요.
> ① 서버가 고른 종류로 하루 칸(S1 10:00 관광 …)을 만들어 프롬프트에 줌 ② 후보 목록은 종류마다 골고루(꼭 갈 곳 먼저, 종류마다 한 곳씩 돌아가며 90곳까지), 한 줄에 종류·평점·리뷰 근거(태그) ③ Gemini는 칸마다 `{day, slot, id, reason}` ④ 서버 검사: 후보 안·칸 종류와 같음(꼭 갈 곳은 예외)·안 겹침·도착 때 영업. 어긴 **그 칸만** 아래 규칙으로 다시 고르고 `notes`에 몇 곳 바꿨는지 적음. 꼭 갈 곳·시간 고정 일정(slot 없음)과 시간이 겹치는 칸은 비움.
>
> Gemini가 실패해도 오류를 내지 않고, `notes`에 적은 뒤 **규칙으로** 초안을 만들어요 (11/03): 꼭 갈 곳·고정 일정 + 하루 칸(10:00 관광·전시·쇼핑, 12:00 점심, 13:40 카페, 15:10 전시·관광, 16:50 쇼핑·카페, 18:30 저녁, 20:30 술집)마다 고른 종류 중 그 시각에 영업하는 곳에서 "점수 − 거리" 가 가장 큰 후보. 점수 = 보정 평점 + 고른 태그가 리뷰에 많으면 태그마다 0.3, 거리는 앞 장소(첫 장소는 출발지·전날 숙소)에서 1km마다 0.3 뺌.
>
> 후보 (11/03): `areaLat`이 있으면 그 중심 반경(구 3km · 동 1.5km)에서 고른 종류마다 보정 평점 순 25곳 (장소 종류는 PlaceMapper `kindCase` 하나로 정해요). 없으면 예전처럼 내 위치·지역 이름.
>
> 숙소 (11/03): `stays`마다 체크인 날 마지막 일정 뒤(+30분, 체크인 시각보다 이르지 않게, 23:30까지)에 숙소 칸 (`placeId` null, `category` "숙소", `memo`에 체크인 시각). 다음 날 첫 장소는 숙소에서 가까운 곳부터.
>
> 리뷰로 확인 (11/04): `needs`마다 ① Gemini가 리뷰에서 찾을 단어를 정함 ("4명이 앉을 자리" → 단체석·단체·자리가 넓…) ② 점수 높은 후보 20곳(꼭 갈 곳 제외)의 `retrip_review`에서 그 단어가 든 리뷰를 곳마다 4개까지 꺼내 단어 앞뒤 60자만 자름 ③ Gemini가 곳마다 `ok`·`bad`·`unknown` + 근거 글 ④ **서버가 근거 글이 ②에서 보낸 리뷰에 그대로 있는지 확인**(없으면 버림). `ok`는 점수 +1.0과 칸 `memo`에 `4명이 앉을 자리: 리뷰 "…"`, `bad`는 후보에서 뺌, 결과는 `notes`에 요청마다 한 줄. 관련 리뷰가 없거나 AI가 안 되면 확인하지 않고 `notes`에만 적어요. 리뷰는 네이버 장소(카페·음식점)에만 있어요
>
> 꼭·가능하면·제한 (11/04): 일정 칸 `importance`를 채워요 — 시간 고정·꼭 갈 곳(`mustVisit`)·꼭 넣을 종류(`mustKinds`, 종류마다 첫 칸)·끝 칸은 `must`, 나머지는 `maybe` (저장하면 여행 중 대안이 `must`는 안 줄임). `wishVisit`은 후보에 넣고 점수 +2.0, 칸 종류가 달라도 넣을 수 있음. 못 넣으면 `notes`에 "가능하면 갈 곳 '…'은(는) … 못 넣었어요". `avoidKinds` 종류는 후보에서 뺌(직접 말한 곳은 남김), `avoidVisit`은 이름이 맞는 후보를 뺌 (뺀 수는 진행 알림 `candidates`의 `detail`). `finish`: 카카오로 끝 장소를 찾고 지역 중심 → 끝 장소 경로로 "마지막 날 일정이 끝나야 하는 시각"(= 도착 시각 − 이동 − 10분)을 정해 그 뒤 칸은 비움. 다 짠 뒤 마지막 일정 → 끝 장소 경로로 다시 재서 늦으면 뒤에서부터 3곳까지 뺌(`must`는 안 빼고 안내). 마지막에 끝 칸(`category` "여행 끝", `fixed` true, `stay` 10) 추가. `maxWalkMin`: 칸 사이 직선 거리를 `분×75m÷1.3` 안으로 고름(그 안에 없으면 제한 없이), 다 짠 뒤 구간마다 경로의 걷는 거리로 분을 계산해 넘는 구간을 `notes`에 3개까지

---

### `GET /api/my/places` · `POST /api/my/places` · `DELETE /api/my/places/{placeId}` (11/06)
내 장소: 친구 소식·장소 상세에서 "저장"한 곳 · 로그인 필요 · 화면: plan/MyPlacesView(`/my/places`), 저장 버튼 components/plan/SavePlaceButton

**GET 응답** 최근 저장 순
```json
[
  { "id": 1, "placeId": "naver-1866981775", "name": "로라멘", "category": "일본식라면", "group": "식당",
    "address": "서울 영등포구 도림로131길 17", "lat": 37.514, "lng": 126.89, "rating": 4.5, "reviewCount": 1456,
    "imageUrl": null, "fromName": "민지", "createdAt": "2026-11-06 16:12" }
]
```
- `group`: 식당(음식점·술집) · 카페 · 놀거리(관광지·문화시설·쇼핑 등). 저장하지 않고 장소 분류로 정해요

**POST 요청** `{ "placeId": "naver-1866981775" }` 또는 `{ "name": "로라멘", "fromName": "민지" }`
- `placeId`가 없으면 이름이 똑같은 장소 중 리뷰가 가장 많은 곳 (친구 소식은 이름만 있어서)
- 응답: 위 목록의 한 줄. 이미 저장한 곳이면 그대로 돌려줘요 (두 번 눌러도 하나)
- 오류: 400 "저장할 장소를 골라 주세요." · 404 "○○을(를) 찾지 못했어요." · 400 "내 장소는 200곳까지 저장할 수 있어요."

**DELETE** `{ "ok": true }` (내 것만 지워져요. 없는 곳이어도 ok)

---

### `POST /api/plans/generate/stream`
`/generate`와 같은 일을 하면서, 단계가 끝날 때마다 진행 알림을 보내요 (11/04). · 로그인 필요 · 화면: plan/GeneratingView

**요청** `/generate`와 같아요. 응답은 `text/event-stream`(SSE: 응답 하나를 열어 두고 서버가 알림을 여러 번 나눠 보냄). 연결은 2분까지.

**알림 순서** (`event:` 이름 + `data:` JSON + 빈 줄)
| event | data | 언제 |
|---|---|---|
| progress | `{step, state, percent, text, detail}` | 단계마다. 오래 걸리는 단계는 `now`(하는 중) → `done`(끝) 두 번 |
| done | `/generate` 응답과 같은 초안 | 마지막 (이걸 받으면 끝) |
| fail | `{status, message}` | 오류 (`/generate`의 오류와 같은 내용). 이걸 받으면 끝 |

| step | percent (done 때) | text 예 | detail 예 |
|---|---|---|---|
| candidates | 20 | 장소 후보 52곳 찾기 | |
| reviews | 25 → 40 | 리뷰로 요청 확인 (4명이 앉을 자리) | 안 맞는다는 리뷰가 있는 1곳 뺌 · 뺀 곳 없음 (`needs`가 없으면 이 단계 없음) |
| ai | 45 → 80 | AI가 칸마다 장소 고르기 / 평점·거리로 장소 고르기 (AI 연결 안 됨) | 5칸 고름 |
| rules | 90 | 영업시간·종류·겹침 검사 | 모두 통과 / 다시 고른 안내 문구 |
| finish | 93 | 광명역 18:30 도착 맞추기 | 16:44 도착 예정 · 1곳 뺌 (`finish`가 없으면 이 단계 없음) |
| walk | 94 | 걷는 시간 확인 (한 번에 15분까지) | 가장 오래 걷는 구간 8분 / 2구간이 15분을 넘어요 (`maxWalkMin`이 없으면 이 단계 없음) |
| fixed | 95 | 18:30 광명역 시간에 맞추기 | (`fixed`가 없으면 이 단계 없음) |

로그인 안 했으면 알림 없이 401 JSON (`/generate`와 같음).

### `GET /api/plans/weather` (11/06)

여행 날짜마다 날씨와 옷차림. 기상청 단기예보(`KMA_SERVICE_KEY`)를 써요. 예보는 오늘부터 3일 뒤까지라 그 뒤 날짜는 숫자 없이 안내만 해요.

- 요청: `?lat=37.5264&lng=126.9336&startDate=2026-11-07&endDate=2026-11-08` (endDate 없으면 하루, 최대 7일)
- 응답: 날짜마다 한 줄

```json
[
  { "date": "2026-11-07", "available": true, "message": null,
    "minTemp": 5, "maxTemp": 16, "dayTemp": 11, "humidity": 70,
    "sky": "비", "maxPop": 70, "rainFrom": "13:00",
    "outfit": "자켓 · 트렌치코트 · 니트 · 청바지",
    "outfitNote": "일교차 11도라 겉옷 하나 더 · 우산 챙기기",
    "source": "기상청 단기예보" },
  { "date": "2026-11-12", "available": false, "message": "11/12 날씨는 3일 전부터 보여요", "source": "기상청 단기예보" }
]
```

- `dayTemp`: 낮(9~21시) 평균 기온. 옷차림은 흔히 쓰는 기온별 옷차림 표(28° 이상 민소매 … 4° 이하 패딩)로 골라요.
- `minTemp`·`maxTemp`: 기상청 최저·최고(TMN·TMX). 오늘이라 그 칸이 지났으면 남은 시간 기온 중 낮은·높은 값.
- `rainFrom`: 낮에 비·눈(PTY ≠ 0)이거나 강수확률 60% 이상인 첫 시각. 없으면 null.
- 오류: 날짜 범위가 이상하면 400, 기상청 키가 없으면 503, 기상청 오류 502.

### `GET /api/plans/hangang-bus` (11/16)

길 안내에서 다음 칸이 예약(고정)일 때, 지하철·버스로 바로 가면 한참 기다려야 하면 "한강버스로도 가요" 한 줄. 선착장·시간표는 ① `db/24_hangang_bus.sql`(읽기만), 길찾기는 `RouteClient`(걸어서 15분 안이면 걷기, 넘으면 버스·지하철. 내린 선착장 → 목적지를 거리로 어림했으면 10분 더), 비는 ④ `LiveWeatherChecker`.

- 요청: `?fromLat=37.5616&fromLng=126.9827&toLat=37.5126&toLng=127.1020&arriveBy=15:00` (+ `now=12:40` 없으면 지금 시각) · 로그인 필요
- 보여 주는 조건 (모두): ① 탈 선착장에 배 5분 전까지 감 ② 예약 10분 전까지 도착 ③ 바로 가면 예약 전 30분 넘게 기다림 ④ 배에서 내리기 전에 비가 시작하지 않음. 하나라도 아니면 **204 (내용 없음)**
- 후보가 여러 개면 목적지에 가장 빨리 도착하는 배. 탈 선착장은 6km 안 가까운 3곳, 내릴 선착장은 목적지 4km 안 가장 가까운 1곳 (중간에 내려 지하철로 갈아타는 안은 안 권함). 여의도 갈아타기는 안 봐요
- 응답 200:

```json
{ "boardPier": "옥수", "alightPier": "잠실", "boardAt": "13:13", "alightAt": "14:03",
  "toBoardMode": "transit", "toBoardMin": 23, "afterAlightMode": "transit", "afterAlightMin": 25,
  "busNo": "3317", "afterAlightDetail": "버스 3317 잠일고등학교→잠실역.롯데월드 6정거장",
  "doorArriveAt": "14:28", "arriveBy": "15:00", "slackMin": 32,
  "directArriveAt": "13:25", "directWaitMin": 95,
  "restMin": 15, "leaveAt": "14:18", "relaxedArriveAt": "14:43" }
```

- 수단: `walk` 걷기 / `transit` 버스·지하철. `busNo`는 내려서 탈 첫 버스 (없으면 null)
- `restMin`: 내린 선착장 근처(한강공원)에서 쉬었다 가도 되는 분. 예약 15분 전 도착 목표로 남는 시간을 5분 단위로 내림, 0~30. `leaveAt`은 쉬고 떠나는 시각, `relaxedArriveAt`은 그때 목적지 도착. 화면은 10분 이상이면 "한강공원에서 15분 둘러보고 14:18 버스 3317 · 14:43 도착 (예약 17분 전)"
- 오류: 로그인 안 하면 401, `arriveBy`·`now`가 HH:mm가 아니면 400

## ④ 여행 중 판별 (live)

`/live/` API 7개는 모두 경로 `{id}`가 여행 번호이고, 본문에 **지금 위치 `lat`, `lng`(number)가 필수**예요.

- "오늘" = 시작 날짜부터 센 오늘의 day
- "남은 일정" = 오늘 칸 중 `state = todo`이면서 지금 있는 곳이 아닌 칸

**공통 오류 (검사 순서대로)**
1. 400 "내 위치를 먼저 찾아 주세요." (lat·lng가 숫자가 아니거나 없음)
2. 404 "여행을 찾을 수 없어요."
3. 400 "진행 중인 여행이 아니에요. 여행 화면에서 '여행 시작'을 눌러 주세요." (status ≠ ongoing)

### `POST /api/trips/{id}/live/track`
GPS 한 점을 저장하고 도착·출발을 기록해요. · 로그인 필요 · 화면: live/LiveView

**요청** `lat`, `lng`, `accuracy`(선택, GPS 정확도 m)

**동작** "지금 있는 칸"(도착했고 아직 출발 안 함)은 한 번에 하나만 둬요.
- 오늘 `todo` 칸 중 제일 가까운 칸이 지금 칸이 아니고, 지금 점·바로 앞 점 둘 다 150m 안이면 그 칸 `arrivedAt` 기록. 지금 칸이 있었으면 그 칸은 `departedAt` 기록 + `state = done`
- 그게 아니고 지금 칸에서 지금 점·바로 앞 점 둘 다 200m 밖이면 지금 칸 `departedAt` 기록 + `state = done`
- 여행의 첫 점이거나 `accuracy`가 100m보다 크면 저장만 하고 판정하지 않아요

**응답** `{ "ok": true }` · **오류** 공통 오류

### `POST /api/trips/{id}/live/status`
지금 상황을 다시 계산해요 (알림·여유·날씨). · 로그인 필요 · 화면: live/LiveView, live/LiveDelayView

**요청** `lat`, `lng`

**응답**

| 필드 | 타입 | 설명 |
|---|---|---|
| now | string | 지금 시각 |
| currentStopId | number (null 가능) | 지금 있는 일정 칸 id (도착했고 아직 출발 안 함, 또는 150m 안) |
| alert | object (null 가능) | 화면 맨 위 알림 1개 `{key, level, title, text, repeat}` |
| alert.key | string | 중복 알림 방지 키. 앞부분: `lost-` 고정 일정에 가장 빠른 방법으로도 못 닿음 (11/12) / `overdue-` 더 머묾 / `closed-` 영업 끝·휴무 (danger), 열려 있지만 닫을 때까지 남은 분이 머무는 시간보다 짧음 (warn) / `late-` 고정 일정 지각 / `leave-` 출발 알림 / `missed-` 지난 일정 / `tight-` 고정 여유 10분 이하 / ~~`next-` 다음 장소 지각~~ (11/12부터 안 보냄) / `rain-` 다음 경로 비 소식 |
| alert.level | string | `danger` / `warn` |
| alert.repeat | boolean (없을 수 있음) | `leave-` 알림에만 `true` |
| leave | object (null 가능) | 출발 시각 ±10분 안일 때만 `{stopId, name, leaveAt, minutesLeft, to, atStop}`. `stopId`는 지금 있는 칸 또는 다음 칸 id. `minutesLeft`는 −10~10(음수=지남), `to`는 다음 장소 이름(null 가능), `atStop`이 `true`면 지금 있는 곳에서 출발 |
| fixed | object (null 가능) | 남은 일정 중 첫 고정 일정 `{id, name, time, lat, lng, eta, slackMin}` |
| hint | string (null 가능) | 고정 일정에 늦을 때 조언 한 줄. 예: "OO은(는) 그대로 갈 수 있어요..." |
| replan | boolean | 다시 짜는 게 좋은가 (지각·영업 끝·지난 일정·더 머묾·다음 장소 10분 넘게 늦음) |
| area | object (null 가능) | '지금 갈 수 있는 구역' 기준 `{slackMin, basis, basisTime, lat, lng}`. `basis`·`basisTime`은 기준 일정(고정 일정, 없으면 다음 일정), `lat`·`lng`는 보낸 내 위치. 남은 일정이 없으면 `null` |
| weather | object (null 가능) | **다음 칸 위치**(남은 칸이 없으면 내 위치) 예보에서 오늘 지금 이후 비·눈(또는 강수확률 60% 이상) 첫 시간 `{time, pop, snow, outdoor}`. `outdoor`는 지금 칸·남은 칸 중 야외이고 비 시작 뒤에도 머무는(떠날 시각 > 비 시작) 일정 이름. 예보가 없거나 실패하면 `null` |
| stops[] | object[] | **오늘의 모든 칸** (done·skipped 포함): `id, placeId, name, category, lat, lng, time, stay, fixed` + 아래 |
| stops[].eta | string | 남은 일정이면 예상 도착, 아니면 계획 `time` |
| stops[].reach | string | `done`(done·skipped) / `here`(지금 있는 곳) / `closed` / `missed`(계획 시간 지남) / `fixed` / `ok` / `tight`(시간 줄이면 OK) / `no`(고정 일정에 못 돌아옴) |
| stops[].closeAt, closedReason, closingSoon | | 영업 정보 일부 |
| stops[].importance | string | 중요도 `must`/`maybe`/`drop` (11/03 추가) |
| stops[].moveMin, moveMode, moveMeters | number, string, number | 남은 칸만: 앞(지금 위치·앞 칸)에서 오는 이동 분·수단(`walk`/`transit`/`car`)·거리(m). 아니면 `null`. 여행 중 화면 카드 사이 이동 칩 (11/03 추가) |
| stops[].meal | boolean | 남은 칸 중 장소 종류(`kind`)가 식당·카페·술집(`food`/`cafe`/`bar`)이면 `true`, 아니면 `false`. "못 가게 됐어요" 버튼에 씀 (11/12 추가) |
| next | object (null 가능) | 내 위치 → 다음 남은 일정 `{id, minutes, coords, source}` |

```json
{ "now": "14:20", "currentStopId": 102,
  "alert": { "key": "leave-102-5", "level": "warn", "title": "5분 뒤 출발해야 해요", "text": "카페OO 출발 14:25 → 청계천", "repeat": true },
  "leave": { "stopId": 102, "name": "카페OO", "leaveAt": "14:25", "minutesLeft": 5, "to": "청계천", "atStop": true },
  "fixed": { "id": 105, "name": "세종문화회관", "time": "19:00", "eta": "18:40", "slackMin": 20, "lat": 37.5725, "lng": 126.9759 },
  "hint": null, "replan": false,
  "area": { "slackMin": 20, "basis": "세종문화회관", "basisTime": "19:00", "lat": 37.57, "lng": 126.98 },
  "weather": { "time": "16:00", "pop": 70, "snow": false, "outdoor": ["청계천"] },
  "stops": [ { "id": 102, "placeId": null, "name": "카페OO", "category": "카페", "lat": 37.57, "lng": 126.98, "time": "13:30", "stay": 55,
               "fixed": false, "eta": "13:30", "reach": "here", "closeAt": null, "closedReason": null, "closingSoon": false } ],
  "next": { "id": 103, "minutes": 12, "coords": [[37.57,126.98],[37.569,126.978]], "source": "estimate" } }
```

**`alert` 고르는 순서** — 여러 개가 맞아도 위에서부터 먼저 맞는 하나만 보내요.

| 순서 | key | 언제 | level |
|---|---|---|---|
| 0 | `lost-{고정 칸}` | 고정 일정에 늦는데(`fixed.slackMin` < 0), 가장 빠른 방법(택시·지하철 갈아타기·대중교통 중 가장 짧은 것)으로 지금 바로 가도 그 시각을 넘김 (유예 0분). `title`은 장소 이름, `text`의 시각 이름은 식당·카페·술집이면 "예약 시각", 그 밖은 "약속 시각". 가장 빠른 방법은 늦는 분이 10분 바뀔 때마다만 다시 계산. 화면은 가운데 놓침 카드, 그 칸이 `stops[].meal`이면 비슷한 가게 찾기도 (11/12) | danger |
| 1 | `overdue-{칸}-{더 머문 분÷5}` | 지금 칸에서 떠날 시각(도착 + 머묾)이 지남 | danger |
| 2 | `closed-{칸}` / `closed-{칸}-short` | 남은 칸이 도착할 때 닫힘·휴무 / 열려 있지만 닫을 때까지 남은 분 < 머무는 시간 | danger / warn |
| 3 | `late-{고정 칸}-{늦는 분÷10}` | 고정 일정 여유(`fixed.slackMin`) < 0, 대안으로 만회 가능. 화면은 위 배너 + [10분 뒤 다시] [알림 끄기](그 예약 늦음 배너 끔, 놓침 카드는 뜸), 누르면 지연 화면 (11/12) | danger |
| 4 | `leave-{칸}-{남은 분}` | `leave`가 있음 (출발 ±10분). `repeat: true` | 남은 분 > 0이면 warn, 아니면 danger |
| 5 | `missed-{칸}` | 계획 시각 + 머묾이 지났는데 도착 기록이 없는 고정(예약) 칸. 느슨한 칸은 시간이 밀릴 뿐이라 안 봄 (11/12: 코드에 맞춰 고침, 예전 문구 "고정 일정 제외"는 틀렸음) | warn |
| 6 | `tight-{고정 칸}` | 고정 일정 여유 ≤ 10분 | warn |
| 7 | ~~`next-{칸}-{늦는 분÷10}`~~ | 11/12부터 알림으로 안 보냄. 지연 알림은 고정 일정 기준만 (앞 일정이 밀린 영향은 고정 일정 예상 도착에 이미 들어 있음). `replan` 판단에는 그대로 씀 | |
| 8 | `rain-{비 시작 HHmm}` | 다음 경로에 비·눈 소식이 있고 그때 야외에 있을 칸이 있음 (`weather.outdoor`). 예보가 바뀌어 비 시작 시각이 달라지면 다시 울림 | warn |

key 끝의 숫자가 바뀔 때만 화면이 같은 알림을 다시 띄워요.

**오류** 공통 오류

### `POST /api/trips/{id}/live/assist`
여행 중 채팅이에요. Gemini가 사용자 말을 분류해요. · 로그인 필요 · 화면: live/LiveView (지도 아래 "AI에게 묻기" → `components/live/AskPanel.vue`)

**요청** `message`(1~300자), `lat`, `lng`, `prevMessage`(바로 앞 질문, 없으면 생략), `prevPlaceIds`(바로 앞에 찾은 장소 id 목록, 최대 10, 없으면 생략)

> 이어지는 질문 (11/13): `prevPlaceIds`가 있고 말에 "이 중/이중/그중/그 중/여기서/거기서"가 있으면 추천으로 보고, 앞 결과 안에서만 찾아요 (SQL 빈칸 `:prev`). 그런 말이 없으면 앞 결과는 쓰지 않아요.

**응답** `kind`에 따라 세 가지 중 하나

| kind | 같이 오는 필드 | 뜻 |
|---|---|---|
| `"places"` | `found` | 추천 요청 → 말을 SQL로 바꿔 바로 찾은 결과 (Text-to-SQL, 11/08). 아래 표 |
| `"ask-radius"` | `category`(기본 "카페"), `tags`(원하는 분위기, 없으면 `[]`) | 추천 요청인데 AI로 못 찾았을 때 → 화면이 반경을 묻고 `/live/recommend`에 `category`·`tags`를 그대로 넘겨 호출 |
| `"alternatives"` | `data` | 일정 바꾸기 요청 → `data`는 `/live/alternatives` 응답 전체 (reason `"request"`) |
| `"text"` | `text` | 그 밖의 질문에 대한 답 |

**오류** 400 "메시지를 1~300자로 입력해 주세요." · 공통 오류 · (alternatives로 가면) 400 "오늘 남은 일정이 없어요."

> 분류는 낱말 규칙이 먼저예요. 한 종류만 걸리면 Gemini를 부르지 않고, 애매할 때만 Gemini(JSON, 정해진 값 중에서만)를 불러요. Gemini가 실패하면 질문(text)으로 보고 오류는 내지 않아요.

**`found` (kind `"places"`)**

| 필드 | 타입 | 설명 |
|---|---|---|
| message | string | 안내 한 줄 ("4곳을 찾았어요", 표에 없는 조건이면 "가격 정보가 없어서 …"처럼 이유) |
| explain | string | 어떻게 찾았는지 한 줄 (Gemini가 씀, 없으면 null) |
| sql | string | AI가 쓴 SQL. 빈칸(`:route`·`:me`·`:next`·`:slack`·`:prev`) 그대로라 좌표 없음. 화면에는 안 보여 줌 (11/13) |
| slack | number | 다음 일정까지 지금 여유(분), 남은 일정이 없으면 null |
| band | string | 지도에 그릴 가는 길 띠 (경로 양옆 190m, GeoJSON). 가는 길로 찾지 않았으면 null |
| area | object (null 가능) | 내 위치 대신 기준으로 삼은 곳 `{name, lat, lng}` ("강남역 근처 카페"면 `{"name": "강남역", …}`). 질문에 다른 곳 이름이 있으면 Gemini가 `place`로 뽑고, 서버가 카카오 검색으로 좌표를 찾아 `:me`를 그곳으로 바꿔요. 이때는 가는 길·다음 장소·여유를 쓰지 않아서 `slack`·`detourMinutes`·`slackAfter`는 null. 그곳을 못 찾으면 `places`는 빈 배열이고 `message`로 안내해요. 내 위치 기준이면 null (11/18) |
| places | array | 찾은 곳 (최대 10, AI SQL이 정한 순서). `id`, `name`, `kind`, `category`, `lat`, `lng`, `rating`(보정 평점), `reviewCount`, `detourMinutes`(가는 길에서 몇 분 더, 없으면 null. 덜 돌아가는 순으로 찾았으면 실제 걷는 길로 다시 잰 값), `walkMinutes`(지금 위치 → 이곳 실제 걷는 시간, 다시 재지 않았으면 null), `isEstimate`(다시 잴 때 길찾기가 실패해 거리로 어림했으면 true), `joinLat`·`joinLng`(가는 길 위 가장 가까운 점), `closeAt`, `closingSoon`, `slackAfter`(`stayMinutes`만큼 머물고 남는 여유, 계산 못 하면 null), `stayMinutes`(머무는 분: 카페는 다음 예약 5분 전 도착에 맞춘 15~60분, 15분도 안 되면 null = "들르면 빠듯해요", 다음 예약이 없으면 30. 카페 아닌 곳은 30, 11/17), `moodReason`·`moodEvidence`(분위기 질문일 때 리뷰 RAG가 고른 이유 한 줄·근거 리뷰 문장. 근거는 실제 리뷰에 있는 글인지 서버가 확인함. 분위기 질문이 아니거나 예전 방식으로 찾았으면 null, 11/15). 지금 닫힌 곳은 빠짐. 분위기 질문("조용한 카페")은 SQL로 후보 30곳을 뽑고 리뷰 RAG(임베딩 → Gemini 판단 → 인용 검사)로 다시 골라요 |

> Text-to-SQL: Gemini가 SQL을 쓰고(좌표 없이 빈칸만) → `SqlChecker`(JSqlParser)가 SELECT 하나·허용한 뷰(`ask_place`·`ask_review`)·함수·상한·LIMIT 10을 검사(떨어지면 이유를 붙여 한 번 더) → 읽기 전용 트랜잭션에서 `ask_reader` 계정 + 3초 제한으로 실행해요 (`db/18_ask_place.sql`). 가는 길(`:route`)은 다음 칸까지 걸어갈 때만 써요. Gemini 실패·검사 두 번 탈락·DB 3초 초과면 `"ask-radius"`로 돌아가요.

> 실제 걷는 길로 다시 재기 (11/13): SQL이 덜 돌아가는 순(`detour_minutes`)이나 내 위치에서 가까운 순(`ST_Distance(…, :me)`)으로 줄 세우면, 후보를 5곳까지 넉넉히 뽑아 TMAP 보행자 길찾기로 다시 재고 줄 세운 뒤 원한 개수만 남겨요. 돌아가는 분 = (나 → 이곳) + (이곳 → 다음 장소) − (나 → 다음 장소).

> `text` 답: 자주 하는 질문(다음 일정·여유·날씨)은 정해진 문장으로, 그 밖은 Gemini가 **서버가 계산한 오늘 상황(live/status)만 근거로** 답해요. 답에 근거에 없는 시각·분이 있으면 버리고 기본 문장으로 바꿔요. 좌표는 Gemini에 보내지 않아요.

> 일정 바꾸기는 대안 A·B·C 화면(`/live/alt`)으로 가요. 비 올 때 실내로 바꾸는 대안은 만들지 않아요 (11/02 결정: 비는 `rain-` 알림만).

### `POST /api/trips/{id}/live/recommend`
반경 안에서 평점 상위 3곳을 추천해요. · 로그인 필요 · 화면: live/LiveView (AskPanel)

**요청**

| 필드 | 타입 | 필수 | 설명 |
|---|---|---|---|
| lat, lng | number | 필수 | 지금 위치 |
| radius | number | 필수 | 반경(m) 100~3000 |
| category | string | | 장소 종류. 식당·맛집·밥 등이면 음식점 전체(카페·디저트 제외), 술집이면 주점·호프·이자카야 등, 그 밖은 분류에 그 말이 들어간 곳 |
| tags | string[] | | 원하는 분위기 `혼밥` / `조용` / `분위기` / `데이트` / `가성비` / `웨이팅없음` (assist의 `tags`를 그대로). 있는 곳에 점수를 더함 |
| similarTo | string | | 놓친 장소 id (11/12). 있으면 그 장소와 업종(`biz_type` 낱말, 예: "일식,초밥")이 하나라도 겹치는 곳만 남기고, 이미 일정에 있는 곳은 빼요. 같은 브랜드 다른 지점(이름에서 끝의 "○○점"을 뗀 이름이 같은 곳)을 맨 앞으로. 머무는 시간은 놓친 칸 그대로로 영업을 확인 |
| onRoute | boolean | | `similarTo`·`toLat`·`toLng`와 같이 `true`면 [다음 고정 일정 가는 길] (11/17 ③, ④ 예지 OK): 놓친 가게 업종 낱말로 반경 안을 따로 찾아서(가까운 200곳 제한에 안 걸리게) 열린 곳 5곳까지. 순서: 평점 4.9 이상 + 리뷰 1000개 이상인 곳을 덜 돌아가는 순(`detour`)으로 맨 앞, 나머지는 평점 × log(리뷰 수) 큰 순. 응답 장소마다 `detour`(m). 없거나 `false`면 지금처럼 3곳 |
| toLat · toLng | number | | `onRoute`일 때 다음 고정 일정 좌표 |

**응답**
```json
{ "places": [ { "id": "…", "name": "카페OO", "category": "카페", "address": "…", "lat": 37.57, "lng": 126.98, "rating": 4.7, "reviewCount": 320,
                "naverUrl": "…", "distance": 180, "open": true, "closeAt": "22:00", "minutesLeft": 455, "closingSoon": false,
                "reasons": ["혼밥하기 좋아요 · 리뷰 15개 중 5개"] } ],
  "closedSkipped": 1 }
```
`places`는 최대 3개, 점수 순 (리뷰 수로 보정한 평점 + 원하는 `tags`가 리뷰에 있으면 더함). 각 항목은 장소 카드(`distance` 항상 있음) + 영업 정보 + `reasons`(추천 이유 칩, 리뷰 근거. 없으면 `[]`). 평점 없는 곳·도착 때 닫힌 곳은 빼고, 도착 때 닫혀서 뺀 수는 `closedSkipped`.

> 리뷰 태그 인정: 그 장소 리뷰 중 2개 이상이면서 (3개 이상 또는 20% 이상). 원하는 `tags`가 없으면 그 장소에 있는 태그를 2개까지 보여 줘요.

**오류** 400 "radius 값이 필요해요." · 공통 오류 · 400 "반경은 100m~3km예요." · 404 "장소를 찾을 수 없어요." (`similarTo`가 없는 장소)

### `POST /api/trips/{id}/live/insert`
추천 장소를 바로 다음 일정으로 넣어요. · 로그인 필요 · 화면: live/LiveView (AskPanel의 "일정에 넣기")

**요청** `placeId`(장소 카드의 `id`), `lat`, `lng`, `replaceStopId`(선택, 11/12: 놓친 예약 칸 id), `afterStopId`(선택, 11/13: 이 남은 칸 바로 뒤에 넣기), `reservedTime`(선택, 11/16 ③·④ 예지 OK: 예약 시각 "15:00". 있으면 새 칸을 고정 일정 🔒 + 그 시각으로)

**동작** 새 칸(카페·디저트·베이커리면 30분, 아니면 60분. 카페는 다음 예약(고정 칸)이 뒤에 있으면 예약 5분 전 도착에 맞춰 15~60분으로 바꿈(늘리거나 줄임) — AI에게 묻기 카드·`/live/preview`와 같은 계산, 11/17)을 넣고 남은 일정 시각을 다시 계산해 저장. 고정 일정에 늦으면 그 앞 칸 머무는 시간을 최대 절반까지 줄임. `replaceStopId`가 있으면 맨 앞 대신 그 칸 자리에 넣고, 그 칸은 `skipped`가 돼요. `afterStopId`가 있으면 그 칸 바로 뒤에 넣어요 (화면: 넣을 자리 고르기 시트, 고를 때마다 `/live/preview`로 바뀐 시각을 보여 줌). `reservedTime`이 있으면 새 칸은 고정 일정이라 그 시각보다 일찍 도착해도 그 시각에 시작하고, 뒤 일정·여유도 그 시각 기준으로 다시 계산해요 (화면: 비슷한 가게 [예약했어요] → 시각 고르기, SimilarSearch).

**응답** `{ "trip": Trip, "message": "카페OO을(를) 다음 일정으로 넣었어요. 세종문화회관에는 12분 여유가 있어요." }`

**오류** 공통 오류 · 404 "장소를 찾을 수 없어요." · 400 "바꿀 일정을 찾을 수 없어요." (`replaceStopId`가 남은 칸이 아님) · 400 "넣을 자리를 찾을 수 없어요." (`afterStopId`가 남은 칸이 아님) · 400 "이미 일정에 있는 곳이에요." (지금 있는 칸이나 남은 칸에 같은 장소가 있음, 11/13) · 400 "예약 시각은 15:00처럼 보내 주세요." (`reservedTime` 모양이 틀림, 11/16)

### `POST /api/trips/{id}/live/skip`
못 가게 된 일정(놓친 예약 등) 하나를 빼고, 남은 일정을 앞으로 당겨 다시 계산해 저장해요. · 로그인 필요 · 화면: live/LiveView (놓침 카드의 "빼고 다음 장소로") · 11/12 추가

**요청** `stopId`(뺄 칸 id, 필수), `lat`, `lng`(지금 위치)

**동작** 그 칸은 `skipped`. 남은 칸은 `/live/apply`와 같은 방식으로 시각을 다시 계산해 저장 (고정 일정 시각은 그대로). 뒤에 남은 칸이 없으면 빼기만 해요.

**응답** `{ "trip": Trip, "message": "스시OO을(를) 빼고 남은 일정을 다시 계산했어요." }`

**오류** 공통 오류 · 400 "바꿀 일정을 찾을 수 없어요." (`stopId`가 남은 칸이 아님)

### `POST /api/trips/{id}/live/link-fit`
여행 중 인스타 링크로 찾은 장소들을 남은 일정에 넣어 봐요. 한 곳씩 칸 사이마다 넣어 보고 방해가 가장 적은 자리를 골라요. **저장하지 않아요** — 고른 일정은 `/live/apply`로 저장해요. Gemini는 쓰지 않아요. · 로그인 필요 · 화면: live/LiveView (LinkAddSheet), live/LinkFitView · 11/04 추가

**요청** `lat`, `lng`(지금 위치, 필수), `places`(필수, 1~5곳): `[{ placeId, name, category, address, lat, lng }]`. `name`·`lat`·`lng` 필수. 이미 남은 일정에 있는 곳은 빼고 넣어요

**계산** (11/18) 원래 있던 칸은 일찍 도착하면 계획 시각까지 기다렸다 시작해요(`eta`도 계획 시각). 그래서 새 장소를 넣어도 원래 칸 사이 빈 시간이 남고 뒤 칸 시각이 당겨지지 않아요. 늦게 도착하면 도착하자마자 시작해서 뒤로 밀려요. 새로 넣는 칸은 도착하자마자 시작, 고정 일정은 늘 계획 시각. 머무는 시간은 그대로. (`/live/alternatives`·`/live/preview`는 전처럼 도착하자마자 시작)

**응답**

| 필드 | 설명 |
|---|---|
| fits | `true`면 다른 칸을 안 바꾸고 넣어도 돼요: 고정 일정에 안 늦고, 문 닫은 곳이 안 늘고, 고정 일정이 없으면 30분 넘게 안 밀림 |
| fixedName | 첫 고정 일정 이름, 없으면 `null` |
| message | 한 줄 안내. 겹칠 때 "○○과(와) 겹쳐요", 바꿀 식당이 2곳 이상이면 "식당 2곳과 겹쳐요" (11/18) |
| best | 방해가 가장 적은 자리에 넣은 일정 (`/live/alternatives`의 대안 하나와 같은 모양) |
| alternatives | 늦어지거나 남은 일정에 같은 종류(식당·카페)가 있을 때 고를 방법. 맨 앞이 추천(`recommended`). 바꾸기 · 둘 다 가되 시간 줄이기 · 한 곳 빼기 · 그대로 넣기. 고를 게 없으면 `[]`. `key`는 `"A"`~`"G"`<br>**바꾸기** (11/18, 늦어져도 같음): 식당 한 곳을 넣으면 바꿀 수 있는(고정·꼭 갈 곳이 아닌) 남은 식당마다 하나씩, 시간 순 (예: [A식당 → 새 식당] [B식당 → 새 식당], 4개까지). 카페 한 곳이면 남은 칸 중 시간 순 첫 번째 카페와 하나. 여러 곳을 넣으면 새 장소마다 같은 종류 칸 하나씩 묶어 하나 (그냥 넣어도 되면 시간 순 첫 번째, 늦어지면 도착 시각이 가장 가까운 칸). 줄이기·빼기는 맨 앞 [바꾸기]의 칸 기준 |

**오류** 공통 오류 · 400 "넣을 장소를 골라 주세요." · 400 "한 번에 5곳까지 넣을 수 있어요." · 400 "넣을 장소의 위치를 알 수 없어요." · 400 "이미 남은 일정에 있어요."

### `POST /api/trips/{id}/live/alternatives`
대안 A·B·C를 만들어요. · 로그인 필요 · 화면: live/AlternativesView, live/AltTrimView, live/AltDropView, live/AltSwapView

**요청**

| 필드 | 타입 | 필수 | 설명 |
|---|---|---|---|
| lat, lng | number | 필수 | 지금 위치 |
| reason | string | | 이유, 기본 `"delay"` (Gemini에게 그대로 전달) |
| request | string | | 사용자 요청 (채팅에서 넘어올 때). 비 올 때 실내 대안은 만들지 않음 (11/02) |

**응답**

| 필드 | 타입 | 설명 |
|---|---|---|
| title | string | 화면 제목 (기본 "{고정 일정}에 늦지 않는 대안" 또는 "남은 일정 대안") |
| subtitle | string | 한 줄 설명 (기본 "지금 위치·시각에서 다시 계산했어요") |
| weather | string (null 가능) | Gemini가 날씨를 봤을 때 한 줄 |
| source | string | `rule` / `gemini` / `gemini+rule` |
| alternatives[] | object[] | 대안 1~3개 (규칙: A 시간 단축 / B 한 곳 빼기 / C 장소 변경) |
| ┗ key, short, title, reason | string | `"A"`·`"B"`·`"C"`(순서대로 다시 붙임), 탭 이름, 대안 이름, 이유 한 문장 |
| ┗ recommended | boolean | 추천 대안 (정확히 하나만 `true`) |
| ┗ finalArrive, slackMin | | 고정 일정(없으면 마지막 일정) 예상 도착과 여유 |
| ┗ closedCount, changes | number | 도착 때 닫힌 곳 수, 바뀌는 칸 수 |
| ┗ coords | number[][] | 전체 경로선 |
| ┗ stops[] | object[] | `id`(새 장소면 `null`), `placeId`, `name, category, lat, lng, stay, fixed, importance`, `eta`(고정 일정은 계획 시각), `moveMin`(앞에서 오는 이동 분), `change`("60분 → 30분" 또는 "새로 추가", 안 바뀌면 `null`), `closedReason`, `closeAt`, `closingSoon`, `naverUrl`(DB에 없는 새 장소일 때만) |

```json
{ "title": "세종문화회관에 늦지 않는 대안", "subtitle": "지금 위치·시각에서 다시 계산했어요", "weather": null, "source": "rule",
  "alternatives": [ { "key": "A", "short": "시간 단축", "title": "머무는 시간 줄이기", "reason": "가는 곳은 그대로, 머무는 시간만 줄여요.",
      "recommended": true, "finalArrive": "18:55", "slackMin": 5, "closedCount": 0, "coords": [[37.57,126.98],[37.5725,126.9759]], "changes": 1,
      "stops": [ { "id": 103, "placeId": "…", "name": "청계천", "category": "관광지", "lat": 37.569, "lng": 126.978, "stay": 30, "fixed": false,
                   "eta": "14:37", "moveMin": 12, "change": "60분 → 30분", "closedReason": null, "closeAt": null, "closingSoon": false, "naverUrl": null } ] } ] }
```

**오류** 공통 오류 · 400 "오늘 남은 일정이 없어요."

> Gemini가 실패하면 규칙 대안만 보내고 오류는 내지 않아요.

### `POST /api/trips/{id}/live/apply`
고른 대안을 일정에 반영해요. · 로그인 필요 · 화면: live/AltTrimView, live/AltDropView, live/AltSwapView → live/AppliedView

**요청** `/live/alternatives`의 **대안 하나를 그대로** + `lat`, `lng` (화면은 `{ ...alternative, lat, lng }`로 보냄)

| 필드 | 필수 | 설명 |
|---|---|---|
| key | | 응답에 그대로 돌려줌 |
| stops | 필수 (1개 이상) | `id`가 남은 일정 칸이면 그 칸을 `eta`·`stay`로 수정 (고정 일정 시각은 안 바꿈, `stay` 기본 60). `id`가 없으면 `lat, lng, placeId, name, category`로 새 칸 추가 (lat·lng 없으면 건너뜀) |
| lat, lng | 필수 | 지금 위치 |

**동작** 대안에 없는 남은 일정 칸은 `state = skipped`로 바뀜.

**응답**
```json
{ "key": "A", "message": "세종문화회관에 늦지 않게 일정을 바꿨어요!",
  "nextAlert": "청계천에서 출발할 시각(15:07) 10분 전부터 1분마다 알려드릴게요. 늦게 도착하면 도착한 시각 기준으로 다시 맞춰요.",
  "stops": [ { "id": 103, "time": "14:37", "name": "청계천", "category": "관광지", "stay": 30, "tag": "changed", "note": "60분 → 30분" } ] }
```
`message`는 "일정을 바꿨어요!" 또는 "{고정 일정}에 늦지 않게 일정을 바꿨어요!". `nextAlert`는 null 가능. `stops`는 오늘 칸(skipped 제외)이고 `tag`는 `done`(다녀옴·지금 있는 곳) / `kept` / `changed`(머무는 시간이 바뀜) / `added`.

**오류** 공통 오류 · 400 "적용할 대안이 없어요."

### `POST /api/trips/{id}/live/preview`
사용자가 고친 남은 일정을 계산만 해요 (저장 안 함). 시간 줄이기 슬라이더·한 곳 빼기·장소 바꾸기 화면이 고를 때마다 불러요. · 로그인 필요 · 화면: live/AlternativesView, live/AltTrimView, live/AltDropView, live/AltSwapView · 11/03 추가

**요청**

| 필드 | 필수 | 설명 |
|---|---|---|
| lat, lng | 필수 | 지금 위치 |
| stops | 필수 (1개 이상) | 갈 순서대로. `id`가 남은 일정 칸이면 그 칸을 `stay`로 계산(고정 일정 머묾은 안 바꿈, `stay`가 없으면 원래 값). `id`가 없으면 `lat, lng, placeId, name, category, stay`로 새 장소(좌표 없으면 건너뜀). **목록에 없는 남은 칸은 뺀 것으로 봄** |

**응답** `/live/alternatives`의 대안 하나와 같은 모양 (`key`는 `null`, `short` "직접 고르기"). `stops[].change`에 "60분 → 30분"·"새로 추가", `changes`는 뺀 칸까지 센 수

> 이동 시간은 `/live/status`와 같은 방식(앞 3구간은 길찾기 API, 나머지는 거리로 추정)이라 적용 뒤 여행 중 화면 숫자와 맞아요. `/live/alternatives`·`/live/swap-candidates`는 후보를 여러 개 비교해서 전부 거리로 추정해요.

**오류** 공통 오류 · 400 "계산할 일정이 없어요."

### `GET /api/trips/{id}/live/swap-candidates`
남은 칸 하나를 바꿀 장소 후보예요. · 로그인 필요 · 화면: live/AltSwapView · 11/03 추가

**요청** 쿼리 `stopId`(필수, 바꿀 남은 칸), `lat`, `lng`(필수, 지금 위치)

**응답** 배열, 최대 10개, 바꿀 칸에서 가까운 순. 바꿀 칸 1.5km 안 · 그 칸 시각에 영업 중(영업시간 모르면 포함) · 평점 있음 · 남은 일정에 없는 곳

| 필드 | 타입 | 설명 |
|---|---|---|
| id, name, category, address, lat, lng, rating, reviewCount, naverUrl | | 장소 카드와 같음 |
| distance | number | 바꿀 칸에서 거리(m) |
| moveMin, eta | number, string | 앞 장소에서 이 장소까지 이동 분, 예상 도착 |
| finalArrive, slackMin | string, number | 이 장소로 바꾸면 고정 일정(없으면 마지막 칸) 예상 도착과 여유 |

**오류** 공통 오류 · 404 "남은 일정에서 찾을 수 없어요." · 400 "고정 일정은 바꿀 수 없어요."

### `POST /api/live/rag/embed`
리뷰 RAG 준비: 아직 임베딩이 없는 주요 동선 장소 500m 안 리뷰 중 20자 이상·가게마다 긴 순 6개(약 1,830개, Gemini 무료 한도 하루 약 1,000개 때문에 범위를 줄임)를 Gemini 임베딩(768차원)으로 바꿔 `review_embedding`에 저장해요. 개발용이라 화면에서 안 불러요. `remaining`이 0이 될 때까지 여러 번 부르면 되고, 이미 한 리뷰는 건너뛰어요. · **리뷰 RAG 관리 계정(ragadmin, `RAG_ADMIN_ACCOUNTS`)만**, 아니면 403 "리뷰 RAG 관리 계정만 쓸 수 있어요." · 11/15 추가

**요청** 쿼리 `limit`(선택, 1~5000, 기본 1000) = 이번에 바꿀 최대 개수

**응답** `{ "embedded": 1000, "remaining": 11731 }` (이번에 바꾼 개수, 아직 남은 개수). Gemini 무료 한도에 걸리면 그때까지 한 만큼만 돌려줘요 (1분쯤 뒤 다시)

**오류** 400 "limit은 1~5000이에요." · 503 "Gemini 키가 없어요…" · 502 "Gemini 임베딩을 받지 못했어요…"

### `POST /api/live/rag/rank`
후보 가게를 분위기에 맞는 순으로 줄 세워 봐요 (벡터만, Gemini 판단 없음). 개발·평가용 · 관리 계정(ragadmin)만 · 11/15 추가

**요청** `{ "mood": "조용한", "placeIds": ["naver-1", …] }` · **응답** `[{ placeId, score, reviews }]` score(근거 리뷰 2개 거리 평균, 작을수록 맞음) 순. 근거 리뷰가 2개 안 되거나 거리 0.40을 넘으면 빠짐

### `POST /api/live/rag/compare`
평가용: 이 점 500m 안 그 종류 가게(고정 후보, 보정 평점 순)를 세 방식으로 골라 상위 5와 걸린 시간을 나란히 줘요. Gemini SQL을 거치지 않아 같은 질문이면 늘 같은 후보예요. · 관리 계정(ragadmin)만 · 11/16 추가

**요청** `{ "lat", "lng", "kind": "cafe", "mood": "오래 앉아 있어도 눈치 안 보이는", "moodWord": "오래" }`

**응답** `{ candidateCount, embeddedCount, keyword: [...], vector: [...], rag: [...], keywordMs, vectorMs, ragMs }` 각 목록은 `{ id, name, reason, quote }` 최대 5개 (reason·quote는 rag만). keyword = A 리뷰 2개 이상에 moodWord 글자, vector = B 임베딩 거리 순, rag = C 벡터 → Gemini 판단 → 인용 검사. B가 임베딩 한도로 실패하면 빈 목록

---

## ⑤ 여행 후·지도 부가 (after)

### `GET /api/route`
길 안내: 지금 위치에서 도착지까지 경로선과 단계별 안내. · 로그인 필요 · 화면: after/RouteGuideView · 11/03 추가

**요청** 쿼리 `fromLat, fromLng, toLat, toLng`(필수), `mode`(`walk` 기본 / `bus` / `subway` / `car`)

**응답**

| 필드 | 타입 | 설명 |
|---|---|---|
| mode | string | 요청한 수단 |
| available | boolean | 이 수단으로 길을 찾았나. `false`면 `message`에 이유 (키 없음, 대중교통 상품 미신청, 버스로만 가는 길 없음 등) |
| message | string (null 가능) | 못 찾은 이유 |
| source | string | `tmap` / `odsay` |
| minutes, meters | number | 걸리는 시간·거리 |
| fare | number (null 가능) | 택시는 예상 택시비, 대중교통은 요금 |
| coords | number[][] | 경로선 `[[위도, 경도], ...]` |
| steps[] | object[] | `lat, lng`(없을 수 있음), `kind`(`start`/`straight`/`left`/`right`/`crosswalk`/`stairs`/`walk`/`bus`/`subway`/`getoff`/`car`/`end`), `text`("좌회전 후 50m 이동", "버스 470 타기"), `detail`("광화문 → 서울역 · 4정거장 · 8분 · ○○ 방면", 없으면 `null`), `key`(놓치면 안 되는 단계) |

> 도보 TMAP 보행자, 택시 TMAP 자동차(예상 택시비), 버스·지하철은 TMAP 대중교통(상품 신청 필요) → 실패하면 ODsay. 버스는 버스만 타는 경로, 지하철은 지하철이 들어간 경로를 골라요. 같은 요청은 1분 동안 다시 부르지 않아요.

**오류** 400 "출발·도착 좌표가 필요해요." · 400 "이동 수단은 walk·bus·subway·car 중 하나예요."

### `GET /api/trips/{id}/payments`
한 여행의 결제 내역, 결제 순. · 로그인 필요 · 화면: after/RetroView (11/07)

**응답** `[{id, stopId, day, paidAt, storeName, amount, method, source, memo, payer}]`

| 필드 | 타입 | 설명 |
|---|---|---|
| stopId | number (null 가능) | 결제 시각에 실제로 있던 일정 칸 (실제 도착 ≤ 결제 < 떠남). `null`이면 이동 중·계획 밖 |
| day | number | 결제 날짜 − 시작 날짜 + 1 |
| paidAt | string | `HH:mm` |
| method | string | `card` / `cash` |
| source | string | `manual`(직접 입력) / `card`(카드 내역 가져옴) / `capture`(나중에) |
| payer | string | 낸 사람: `나` / `동행 1` / `동행 2` … (정산용, 11/07). 기본 `나` |

**오류** 404 "여행을 찾을 수 없어요." (남의 여행 포함)

### `POST /api/trips/{id}/payments`
결제 하나 저장. 일정 칸(`stopId`)은 서버가 결제 시각으로 붙여요. · 로그인 필요 · 화면: after/RetroView (11/07)

**요청** `{paidAt: "2026-11-04T11:35", storeName, amount, method?, source?, memo?, payer?, approvalNo?}` — `payer` 없으면 `나` — `method` 없거나 모르는 값이면 `card`, `source` 없거나 모르는 값이면 `manual` — `approvalNo`는 카드 내역에서 가져올 때 그 승인번호 (11/16 추가, 없어도 됨)

**응답** 저장한 결제 하나 (위 목록과 같은 모양)

**오류** 400 "가게 이름을 적어 주세요." · 400 "가게 이름은 100자까지예요." · 400 "금액은 1원 이상이에요." · 400 "메모는 200자까지예요." · 400 "결제 시각은 yyyy-MM-ddTHH:mm 모양이에요." · 400 "여행 기간 안의 결제만 넣을 수 있어요." · 404 "여행을 찾을 수 없어요."

### `PUT /api/trips/{id}/payments/{paymentId}/payer`
결제의 낸 사람 바꾸기. 정산(1인당 금액, 누가 누구에게)은 화면에서 계산해요. · 로그인 필요 · 화면: after/RetroView (11/07)

**요청** `{payer: "동행 1"}` · **응답** 바꾼 결제 하나 (목록과 같은 모양)

**오류** 400 "낸 사람을 골라 주세요." · 400 "낸 사람 이름은 20자까지예요." · 404 "여행을 찾을 수 없어요." · 404 "결제를 찾을 수 없어요." (이 여행 결제가 아님)

### `GET /api/trips/{id}/companions`
같이 간 사람 목록, 보이는 순서대로. **처음 부르면** 여행 인원(`people`)만큼 `나`, `동행 1` … 을 만들어 저장해요. · 로그인 필요 · 화면: after/RetroView (11/07)

**응답** `[{id, tripId, name, friendMemberId, sortNo, shareAmount}]` — `sortNo` 0이 `나`. `friendMemberId`는 친구 기능(①)이 생기면 친구 회원 번호, 지금은 `null`

### `POST /api/trips/{id}/companions`
같이 간 사람 추가 (맨 뒤). **요청** `{name}` · **응답** 바뀐 목록

### `PUT /api/trips/{id}/companions/{companionId}`
이름 바꾸기. 그 사람이 낸 결제의 `payer`도 같이 바꿔요. **요청** `{name}` · **응답** 바뀐 목록

### `DELETE /api/trips/{id}/companions/{companionId}`
같이 간 사람 빼기. 그 사람이 낸 결제는 `나`가 낸 것으로 바꿔요. `나`는 못 빼요. **응답** 바뀐 목록

**오류 (넷 공통)** 400 "이름을 적어 주세요." · 400 "이름은 20자까지예요." · 400 "같은 이름이 있어요." · 400 "'나'는 이름을 바꿀 수 없어요." · 400 "'나'는 뺄 수 없어요." · 404 "같이 간 사람을 찾을 수 없어요." · 404 "여행을 찾을 수 없어요."

### `DELETE /api/trips/{id}/payments/{paymentId}`
결제 하나 지우기. · 로그인 필요 · 화면: after/RetroView (11/07) · 응답 없음(200)

**오류** 404 "결제를 찾을 수 없어요." (이 여행 결제가 아님) · 404 "여행을 찾을 수 없어요."

### `PUT /api/trips/{id}/companions/{companionId}/share`
더치페이 낼 돈 직접 정하기. 정산 계산은 화면에서: 정한 사람은 그 금액, 나머지 사람은 (합계 − 정한 금액들)을 똑같이 나눠요(10원 단위, 남는 돈은 자동 중 첫 사람). · 로그인 필요 · 화면: after/RetroView (11/07)

**요청** `{amount: 20000}` (0 이상) 또는 `{amount: null}` (자동으로 되돌리기) · **응답** 바뀐 같이 간 사람 목록

**오류** 400 "금액은 0원 이상이에요." · 404 "같이 간 사람을 찾을 수 없어요." · 404 "여행을 찾을 수 없어요."

### `GET /api/trips/{id}/card-transactions`
카드 승인내역. **지금은 목업**: 실제로 다녀온 곳마다 (도착 + 20분, 분류로 정한 금액), 계획 없이 머문 곳마다 (도착 + 20분, 9,800원), 숙소로 보이는 곳은 (도착 + 5분, 89,000원). CODEF 개인카드 승인내역(`/v1/kr/card/p/account/approval-list`)과 연결함(11/07): `CODEF_SERVICE_TYPE`이 `demo`·`product`이고 카드사 연결(connectedId)이 있으면 **진짜 내역**(정상 승인만, 부분취소는 뺀 금액, 여행 기간 안만), `sandbox`면 연결만 확인하고(샌드박스는 값이 `****`로 가려져 옴) 목업, 키가 없으면 목업. 카드사 연결이 없는데 데모 키면 400 "카드사를 먼저 연결해 주세요." CODEF 실패는 502. · 로그인 필요 · 화면: after/RetroView (11/07)

**응답** `[{approvalDate: "20261104", approvalTime: "113500", approvalNo, paidAt: "2026-11-04T11:35", day, storeName, amount, imported}]` 결제 시각 순. `approvalDate`·`approvalTime`은 CODEF 승인내역의 `resUsedDate`·`resUsedTime` 모양, `paidAt`·`approvalNo`는 가져올 때 POST에 그대로 씀. `approvalNo`: 승인번호(CODEF `resApprovalNo`, 목업은 날짜·시각·순번으로 만듦, 11/16 추가). `imported`: 같은 승인번호가 이미 결제 내역에 있으면 `true` (승인번호 없이 예전에 가져온 결제는 같은 날·시각·가게·금액으로 비교)

**오류** 404 "여행을 찾을 수 없어요."

### `GET /api/trips/{id}/retro`
회고: 계획과 실제를 비교하고 GPS 선을 줘요. · 로그인 필요 · 화면: after/RetroView

**요청** 경로 `id`

**응답**

| 필드 | 타입 | 설명 |
|---|---|---|
| id, title, startDate, endDate | | 여행 정보 |
| people | number | 여행 인원 (정산 1인당 금액, 11/07 추가) |
| visited | number | 실제 도착 기록(`arrivedAt`)이 있는 일정 칸 수 |
| stops[] | object[] | 모든 일정 칸 (skipped 포함): `id, day, name, category, lat, lng, time, stay, state` + 아래 |
| stops[].actualArrive | string (null 가능) | 실제 도착 시각 `HH:mm`. 안 갔으면 `null` |
| stops[].actualStay | number (null 가능) | 실제 머문 분. 출발 기록이 없으면 `null` |
| track[] | object[] | GPS 점 (기록 순) `{lat, lng, day, time}`. `day` = 기록 날짜 − 시작 날짜 + 1 |
| movedMeters | number | 이동 거리(m). GPS 점 사이 거리를 기록 순서대로 더한 값. 탈것으로 이동한 거리도 포함. 점이 2개 미만이면 `0` |
| extraStops[] | object[] | 계획 없이 머문 곳 (11/07 추가). GPS로 찾음, 없으면 `[]`. `{day, name, lat, lng, arrive, stay, kind}` |
| extraStops[].arrive, stay | string, number | 온 시각 `HH:mm`, 머문 분 |
| extraStops[].kind | string | `visit`(들른 곳) / `lodging`(숙소로 보이는 곳: 자정을 넘겨 머묾) |
| extraStops[].name | string (null 가능) | 근처 장소 이름 (② `getNearbyPlaceList`): 들른 곳은 80m 안 가장 가까운 곳, 숙소로 보이는 곳은 150m 안 숙박(STAY). 못 찾으면 `null` |

> 머문 곳 찾기 (11/07): GPS 점을 앞에서부터, 덩어리 첫 점에서 **100m** 안에 연달아 있는 점끼리 묶어요. 머문 분 = 덩어리를 벗어난 첫 점 시각 − 첫 점 시각 (날짜까지 넣어 계산해서 밤을 넘겨도 맞음). **15분** 이상이고, 같은 날 계획 장소에서 **150m** 밖이고, 그 시각에 같은 날 계획 장소의 실제 도착 ~ 떠남 기록 안이 아니면 머문 곳이에요. 마지막 덩어리는 끝을 몰라서 빼요. 넓은 곳(궁궐·공원)에 계획 없이 가면 여러 조각으로 나올 수 있어서, 이름을 붙인 뒤 바로 앞 조각과 이름·종류가 같고 30분 안에 이어지면 하나로 합쳐요.

```json
{ "id": 12, "title": "서울 하루", "startDate": "2026-10-20", "endDate": "2026-10-20", "visited": 1,
  "stops": [ { "id": 101, "day": 1, "name": "경복궁", "category": "관광지", "lat": 37.5796, "lng": 126.977,
               "time": "10:00", "stay": 90, "state": "done", "actualArrive": "10:03", "actualStay": 112 } ],
  "track": [ { "lat": 37.5794, "lng": 126.9768, "day": 1, "time": "10:03" } ], "movedMeters": 0 }
```

**오류** 404 "여행을 찾을 수 없어요."

### 사진·영상 공통: Photo

| 필드 | 타입 | 설명 |
|---|---|---|
| id | number | 사진 번호 |
| stopId | number (null 가능) | 찍은 일정 칸. `null`이면 이동 중에 찍은 것 |
| mediaType | string | `photo` / `video` |
| url | string | 파일 주소 `/api/photos/{id}/file` |
| durationSec | number (null 가능) | 영상 길이(초). 사진이면 `null` |
| day | number | 몇째 날 (찍은 날짜 − 시작 날짜 + 1) |
| takenAt | string | 찍은 시각 `HH:mm` |

### `GET /api/albums`
앨범: 내 지난 여행(`status`가 `done`, 휴지통 제외)을 최근 순으로, 여행마다 사진 앞 8장. · 로그인 필요 · 화면: after/AlbumView · 11/06 추가

**응답** 배열

| 필드 | 타입 | 설명 |
|---|---|---|
| tripId, title, startDate, endDate | | 여행 정보 |
| placeCount | number | 일정 칸 수 (건너뛴 곳 빼고) |
| photoCount, videoCount | number | 사진·영상 수 |
| photos[] | Photo[] | 찍은 순 앞 8개. 없으면 `[]` |

```json
[ { "tripId": 12, "title": "종로 하루 여행", "startDate": "2026-11-01", "endDate": "2026-11-01",
    "placeCount": 3, "photoCount": 8, "videoCount": 1,
    "photos": [ { "id": 5, "stopId": 101, "mediaType": "video", "url": "/api/photos/5/file", "durationSec": 12, "day": 1, "takenAt": "10:20" } ] } ]
```

### `GET /api/trips/{id}/photos`
한 여행의 사진·영상 전체 (찍은 순). · 로그인 필요 · 화면: after/RetroView, after/AlbumView · 11/06 추가

**응답** Photo 배열 · **오류** 404 "여행을 찾을 수 없어요."

### `POST /api/photos`
사진·영상 여러 개를 한 번에 올려요. 찍은 시각으로 여행과 일정 칸을 찾아 분류해요. · 로그인 필요 · 화면: after/AlbumView · 11/06 추가

**요청** `multipart/form-data`

| 필드 | 필수 | 설명 |
|---|---|---|
| files | O | 파일 여러 개 (JPG·PNG·WEBP·HEIC 사진, MP4·MOV 영상) |
| takenAts | O | 파일 순서대로 찍은 시각 `yyyy-MM-ddTHH:mm` (브라우저가 읽은 파일 수정 시각) |
| durations | O | 파일 순서대로 영상 길이(초). 사진은 `0` |
| tripId | | 있으면 이 여행에 넣어요(이날 사진 불러오기). 없으면 찍은 날짜가 기간 안에 드는 내 여행을 찾아요 |

**분류 규칙**
1. 여행: `tripId`가 있으면 그 여행, 없으면 찍은 날짜가 `startDate ~ endDate` 안인 내 여행. 못 찾은 파일은 저장하지 않고 `unmatchedCount`에 세요.
2. 일정 칸: 그날(`day`)의 칸 중 `시작 ≤ 찍은 시각 < 끝`인 칸. 시작·끝은 실제 도착·출발 시각, 없으면 계획 시각(`time`, `time + stay`). 맞는 칸이 없으면 `stopId = null`(이동 중).

**응답** `{ "savedCount": 9, "unmatchedCount": 1 }`

**오류** 400 "사진이나 영상을 올려 주세요." · 400 "사진·영상 파일만 올릴 수 있어요." · 400 "파일은 100MB까지예요." · 400 "찍은 시각 개수가 파일 개수와 달라요." · 400 "날짜 형태를 잘못가져왔어요. 찍은 시각은 yyyy-MM-ddTHH:mm 모양이에요." · 500 "파일을 저장하지 못했어요." · 404 "여행을 찾을 수 없어요."

> 파일은 서버 폴더(`PHOTO_DIR`, 기본 `uploads/photos`)에 새 이름으로 저장하고, DB `photo`에는 이름만 넣어요.

### `GET /api/photos/{photoId}/file`
사진·영상 파일 자체. 내 여행의 사진만 줘요. · 로그인 필요 · 11/06 추가

**응답** 파일 (Content-Type `image/jpeg`, `video/mp4` 등) · **오류** 404 "사진을 찾을 수 없어요."

### `GET /api/trips/{id}/shorts`
추억 쇼츠에 띄울 사진마다 감성 자막과 여행 전체 분위기. · 로그인 필요 · 화면: after/ShortsView · 11/14 추가

**만드는 방법**
1. 사진(찍은 순) 앞 12장을 한 장씩 Gemini에 보내 `{caption, mood}`를 받아요. 보내기 전에 가로 768px JPEG로 다시 그려서 EXIF(GPS 좌표 등)를 빼요. 함께 보내는 글은 장소 이름과 시간대(오전·오후·저녁)뿐이에요.
2. 여행 분위기 `mood` = 사진 분위기 중 가장 많이 나온 것. `잔잔함`·`신남`·`설렘`·`뭉클` 중 하나 (나중에 BGM 고르기에 씀).
3. Gemini 키가 없거나 실패한 사진, 영상, 13번째부터는 기본 자막 "경복궁에서 보낸 오후"(장소를 모르면 "이동하며 담은 오후"). 이때 오류는 내지 않아요.
4. 만든 결과는 서버 메모리에 기억해서, 사진 수가 그대로면 다시 부르지 않아요 (서버를 다시 켜면 새로 만듦).

**응답**
```json
{ "mood": "잔잔함",
  "captions": [ { "photoId": 12, "caption": "한옥 지붕 위로 내려앉은 오후" } ] }
```
`captions`는 `GET /api/trips/{id}/photos`와 같은 순서·같은 개수예요.

**오류** 404 "여행을 찾을 수 없어요."

---

## 서로 맞춰야 하는 API

내 API를 다른 번호가 쓰고 있으면, 바꾸기 전에 그 번호 담당자에게 꼭 확인해요.

| API (주인) | 쓰는 곳 | 맞춰야 하는 이유 |
|---|---|---|
| `GET /api/auth/me` (①) | `router/index.js` → 모든 화면 | 응답 `{username, nickname, admin}`이 바뀌면 로그인 판정이 전부 깨짐 |
| `GET /api/config/public` (①) | ②③④⑤ 지도 화면 전부 | `kakaoJsKey` 이름·빈 객체 규칙이 바뀌면 모든 지도가 안 뜸 |
| Trip·Stop·장소 카드 모양 (②) | ①~⑤ 거의 모든 API | 필드 이름·타입이 바뀌면 쓰는 곳이 다 깨짐 |
| `POST /api/trips` (②) | ③ `/plans/generate` 결과를 그대로 저장 | 초안 Stop 모양과 ②의 Stop 검사 규칙(time HH:mm, stay 0~720, transports 1개 이상)이 맞아야 저장됨 |
| `GET /api/trips/{id}` (②) | ④ LiveView, ⑤ RetroView | Trip·Stop 필드(`status`, `stops[].id/placeId/fixed/time`)를 직접 씀 |
| `POST·PUT·DELETE /api/trips/{id}/stops...` (②) | ④ PinEditView | 수정 때 `mode`·`memo`를 안 보내면 지워지는 규칙, 응답이 Trip 전체라는 점을 같이 알아야 함 |
| `POST /api/trips/{id}/finish` (②) | ④ LiveView | 여행 끝내기 버튼이 ④ 화면에 있음 |
| `POST /api/trips/{id}/chats` (②) | ③ PlanChatView, ④ LiveView | `{role, text, at}` 형식으로 저장. `at` 형식이 다르면 저장 시각이 바뀜 |
| `GET /api/places/search`·`/nearby`·`/{id}` (②) | ③ PlaceSearchView | 장소 카드 모양을 같이 씀. `distance`는 lat·lng를 보냈을 때만 있음 |
| `POST /api/plans/generate` (③) | ② PlanCheckView → `POST /api/trips` | 초안 Stop·`transports`가 ②의 저장 규칙과 맞아야 함 (조건에 transports가 없으면 `[]`로 와서 저장 400) |
| `POST /api/plans/check` (②) | ③ 일정 생성 후 점검 | 응답 `legs[].mode`는 `walk/transit/car`라 Stop.mode(`taxi`)와 다름 |
| `POST /api/trips/{id}/live/recommend` (④) | 응답 항목이 ②의 장소 카드 + 영업 정보 | ②가 장소 카드·영업 정보 모양을 바꾸면 ④ 화면이 바뀜 |
| `POST /api/trips/{id}/live/insert`·`/skip`·`/status`·`/alternatives`·`/apply` (④) | 안에서 ②의 Trip·Stop을 읽고 고침 | Stop `state`·`fixed`·`arrivedAt` 뜻이 바뀌면 알림·대안이 달라짐 |

---

## 정해야 할 것

예전 코드에서 확인된 문제예요. 고치려면 API 규칙대로 담당자가 확인한 뒤 이 파일도 같이 고쳐요.

| 담당 | 내용 |
|---|---|
| 공통 | 경로의 `{id}`에 숫자가 아닌 값을 넣으면 500이 남. 400으로 바꿀지 |
| ② | `PUT /stops/{stopId}`에 `state`로 `todo/done/skipped` 밖의 값을 보내면 500이 남. 400 검사를 넣을지 |
| ② | `POST /api/plans/check`에 `startDate`나 `stay`가 없으면 500이 남. 400으로 바꿀지 |
| ③ | `POST /api/plans/generate`에 날짜 형식이 틀리면 500이 남. 400으로 바꿀지 |
| ③ | `POST /api/plans/chat`의 `conditions` 값 타입을 서버가 다시 검사하지 않음 |
