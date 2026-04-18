# Plans

## 2026-04-18 Hardcore Progression Plugin

- Status: clarified
- Source of truth: `.omx/specs/deep-interview-minecraft-plugin.md`
- Goal: 하드코어 생존 서버용 경제/암시장/차원 개방/수급 제한 플러그인 설계 및 구현
- Dependencies: Paper, GriefPrevention, Vault, EssentialsX Economy, existing deathban plugin
- Source project: `HardcoreProgressionPlugin/`
- Notes:
  - 서버 런타임 기준은 `Paper 1.21.11 stable`로 조정
  - 서버 상점은 클레임 블록만 판매
  - 서버 매입은 다이아/금/철/네더라이트 주괴만 지원
  - 암시장은 일일 1회 무작위 30분 개장
  - 부활의 증표는 실제 사망 시 deathban만 면제
  - 운영 기준 시간대는 KST
  - 현재 워크스페이스에는 `java`/`gradle`이 없어 실제 빌드 검증은 보류
