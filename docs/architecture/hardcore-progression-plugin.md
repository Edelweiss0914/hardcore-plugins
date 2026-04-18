# Hardcore Progression Plugin Architecture

## Goal

이 플러그인은 하드코어 시즌 서버의 핵심 운영 규칙을 한곳에 모은다.

- Vault + EssentialsX Economy 기반 화폐 흐름
- GriefPrevention 클레임 블록 구매 연동
- 날짜 기반 차원 개방
- 엔더진주/블레이즈/성직자/피글린 물물교환 제한
- 일일 무작위 30분 암시장
- deathban 플러그인과 연동되는 부활의 증표

## Module Layout

프로젝트 루트: `HardcoreProgressionPlugin/`

- `config`
  - 정적 설정 로딩
  - 운영 시간, 가격표, 암시장 위치 목록
- `state`
  - `state.yml` 기반 런타임 상태 저장
  - 시즌 시작일, 일차 오버라이드, 일일 암시장 스케줄, 입찰 내역, 보상 큐
- `integration`
  - Vault 반사 연동
  - GriefPrevention claim block 반사 연동
  - HardcoreDeathban 반사 연동 + YAML fallback
- `progression`
  - KST 기준 시즌 일차 계산
  - 운영 시간 창 계산
- `market`
  - 암시장 스케줄링
  - NPC 스폰/제거
  - 입찰 기록, 정산, 보상 지급
- `revival`
  - 부활의 증표 아이템 정의
  - deathban 면제 처리
- `listener`
  - 차원 진입 제한
  - 수급 제한
  - 네더/엔드 클레임 생성 차단
- `command`
  - `claimshop`
  - `blackmarket`
  - `hcadmin`

## Key Design Decisions

### 1. 외부 플러그인은 직접 링크하지 않고 반사로 연동

이유:

- 현재 워크스페이스에는 `GriefPrevention.jar`만 보이고 `Vault`/`EssentialsX` jar는 없다.
- 로컬 빌드 환경도 아직 정비되지 않았다.
- compile-only jar 유무에 덜 민감하게 유지해야 한다.

적용:

- Vault: `ServicesManager`에서 Economy provider를 반사 호출
- GriefPrevention: `GriefPrevention.instance.dataStore.getPlayerData(UUID)` 경로를 반사 호출
- HardcoreDeathban: `clearDeathBan(UUID)` 호출을 우선 시도하고 실패 시 `death-bans.yml` fallback

### 2. 클레임 블록 구매는 bonus claim blocks에 적립

이유:

- GriefPrevention 소스 기준 `bonusClaimBlocks`는 "gifted or purchased via economy integration" 용도다.
- 플레이타임 적립분(`accruedClaimBlocks`)과 분리해 관리할 수 있다.

### 3. 부활의 증표는 deathban 면제 전용

역할 분리:

- 불사의 토템: 바닐라 생존
- 부활의 증표: 실제 사망 이후 deathban만 면제

구현 전략:

- `PlayerDeathEvent`에서 증표 소모 예약
- deathban 플러그인이 밴을 기록하더라도 즉시 `clearDeathBan`
- `PlayerKickEvent`에서 증표 사용자의 death kick을 취소
- 다음 틱에 강제 respawn

### 4. 암시장은 "명령 기반 경매"로 시작

단순화:

- GUI 대신 명령어 입찰
- 엔더진주: 일일 상위 4명에게 1개씩
- 부활의 증표: 일일 상위 1명

이유:

- 구현 복잡도를 낮추면서 서버 시즌 운영에는 충분하다.
- 추후 GUI로 확장 가능하다.

### 5. 암시장 위치는 설정 가능한 후보군 중 일일 무작위 선택

이유:

- 완전 랜덤 월드 좌표는 안전 지형 검사가 필요하고 운영 리스크가 높다.
- 운영자가 후보 위치를 사전에 curated 할 수 있다.

fallback:

- 후보 위치가 비어 있으면 오버월드 스폰 사용

## Runtime Flow

### Claim Shop

1. 플레이어가 `/claimshop sell <material> <amount>`로 자원 판매
2. Vault 경제 잔액 증가
3. `/claimshop buy <blocks>`로 클레임 블록 구매
4. Vault 출금 성공 시 GriefPrevention bonus claim blocks 증가

### Season Progression

1. `SeasonClock`가 `state.yml`의 시즌 시작일 또는 최초 실행일을 읽음
2. KST 기준 현재 일차 계산
3. 차원 잠금 리스너가 일차에 따라 네더/엔드 이동 차단

### Black Market

1. 하루가 바뀌면 오늘의 개장 시간과 위치를 결정
2. 운영 시간 창 내부에서 무작위 30분만 개장
3. NPC 스폰 + 방송 + 신호기 유사 파티클 + 나침반 추적 허용
4. `/blackmarket bid pearl|token <amount>`로 입찰
5. 마감 시 자동 정산, 승자 보상 지급, 금액 출금

### Revival Token

1. 플레이어 사망
2. 토템이 발동하면 증표는 소모되지 않음
3. 실제 사망이면 증표 1개 소모
4. deathban 기록 제거
5. death kick 취소
6. 강제 리스폰

## Config Surface

핵심 설정:

- `season.timezone`
- `season.operation-window.start/end`
- `economy.claim-block-price`
- `economy.buyback`
- `black-market.duration-minutes`
- `black-market.locations`
- `restrictions.blaze-spawn-chance`

## Known Risks

- deathban 플러그인은 공식 API가 없어 반사/저장소 fallback에 의존한다.
- 로컬 환경에서 `java`/`gradle`이 PATH에 없어 즉시 빌드 검증이 막혀 있다.
- 암시장 후보 위치를 설정하지 않으면 초기 동작은 월드 스폰 기반으로 단순화된다.

## Next Verification

- JDK/Gradle 또는 IDE import 환경 확보 후 실제 compile
- GriefPrevention 반사 연동 메서드명 확인
- deathban kick 취소 + clearDeathBan 순서 검증
- 암시장 정산/리스폰 흐름 수동 테스트
