# Hardcore Progression Plugin Operations

## Required Plugins

- Paper 1.21.11 stable
- Vault
- EssentialsX Economy
- GriefPrevention
- HardcoreDeathban

## Project Location

- Source project: `HardcoreProgressionPlugin/`
- Runtime jar target: `HardcoreProgressionPlugin/build/libs/*.jar`

## Initial Setup

1. 빌드 후 jar를 `plugins/`에 배치
2. 서버를 한 번 실행해 기본 `config.yml`, `state.yml` 생성
3. `black-market.locations`에 후보 좌표를 입력
4. 서버 재시작

## Required Configuration

### `black-market.locations`

형식:

- `"world,100,64,-20"`
- `"world,-230,70,415"`

후보 위치가 없으면 암시장은 오버월드 스폰을 사용한다.

### `season.operation-window`

기본값:

- 시작: `20:00`
- 종료: `24:00`

### `economy.buyback`

기본값:

- `DIAMOND: 1000`
- `GOLD_INGOT: 150`
- `IRON_INGOT: 50`
- `NETHERITE_INGOT: 10000`

## Admin Commands

- `/hcadmin status`
- `/hcadmin day set <n>`
- `/hcadmin day clear`
- `/hcadmin market open`
- `/hcadmin market close`
- `/hcadmin market reroll`
- `/hcadmin money give <player> <amount>`
- `/hcadmin token give <player> [amount]`

## Player Commands

- `/claimshop prices`
- `/claimshop sell <material> <amount>`
- `/claimshop buy <blocks>`
- `/blackmarket status`
- `/blackmarket compass`
- `/blackmarket bid pearl <amount>`
- `/blackmarket bid token <amount>`

## State Files

- `plugins/HardcoreProgressionPlugin/config.yml`
- `plugins/HardcoreProgressionPlugin/state.yml`

`state.yml`에는 아래가 저장된다.

- 시즌 시작일
- 일차 오버라이드
- 오늘의 암시장 개장 시간
- 입찰 내역
- 오프라인 보상 큐

## Validation Checklist

- Vault 경제 인식 여부
- 테스트 계정에 `hardcoreprogression.dimension.bypass` 권한이 없는지 확인
- `/claimshop sell` 입금
- `/claimshop buy` claim block 증가
- 네더/엔드 일차 제한
- 엔더진주 일반 수급 차단
- 암시장 자동 개장/종료
- 증표 사용 시 deathban 면제

## Version Notes

- EssentialsX 2.21.2는 Paper `26.1.2.build.*-alpha` 문자열에서 초기화 실패가 확인됐다.
- 서버 경제를 안정적으로 사용하려면 Paper `1.21.11 stable` 조합을 기준으로 운영한다.
- 이 프로젝트는 Paper API `1.21.11-R0.1-SNAPSHOT` 기준으로 컴파일한다.
