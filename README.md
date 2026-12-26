# Aetherfall | 별빛의 서약

마인크래프트 1.20.1용 Forge 판타지 RPG 모드입니다. 열 가지 전투 계열과 무기별 고유 기술, 보스 던전, 정예 몬스터, 부적을 추가합니다.

- 제작자: YJ
- 최신 버전: 0.7.0
- 필요 환경: Minecraft 1.20.1, Forge 47.x

## 설치

1. Minecraft 1.20.1용 Forge 47.x를 설치합니다.
2. [Aetherfall-1.20.1-0.7.0.jar](releases/Aetherfall-1.20.1-0.7.0.jar)를 내려받습니다.
3. 파일을 `.minecraft/mods` 폴더에 넣고 Forge 프로필로 실행합니다.

모드 파일은 한 버전만 넣어야 합니다. 이전 버전은 [releases](releases) 폴더에 있습니다.

## 던전과 보스

0.7.0은 데이터 검사만 마쳤고 아직 실제 게임에서 테스트하지 않았습니다. 기존 월드는 백업한 뒤 사용하세요. 던전은 새로 생성되는 땅에만 나타납니다.

| 던전 | 위치 | 보스 | 권장 레벨 | `/locate structure` |
|---|---|---|---|---|
| 발가르의 산채 | 숲, 타이가, 수풀 산비탈 | 강철맹세 발가르 | 4 | `aetherfall:keep` |
| 별빛 첨탑 | 눈 덮인 타이가, 자작나무 숲, 꽃 숲, 바람 부는 언덕 | 별을 잃은 세라핀 | 5 | `aetherfall:spire` |
| 왕의 대성채 | 평원, 해바라기 평원 | 망국의 왕 알드릭 | 6 | `aetherfall:castle` |
| 얼음 궁전 | 눈 덮인 평원, 역고드름 | 얼음 여왕 이스카리아 | 6 | `aetherfall:ice` |
| 밀림의 고대 사원 | 정글 | 밀림의 수호자 카안 | 7 | `aetherfall:jungle` |
| 거인의 묘지 | 네더 영혼 모래 골짜기 | 망각의 군주 모르가스 | 7 | `aetherfall:ossuary` |
| 태양의 대신전 | 사막 | 태양왕 세트라 | 8 | `aetherfall:sun` |
| 검은 대성당 | 어두운 숲, 늪, 맹그로브 늪 | 검은 주교 말라카이 | 8 | `aetherfall:cathedral` |
| 투신의 원형투기장 | 사바나, 악지 | 투신 브론 | 9 | `aetherfall:arena` |
| 균열의 성채 | 네더 뒤틀린 숲 | 균열의 사냥꾼 네리아 | 9 | `aetherfall:citadel` |
| 벚꽃 천탑 | 벚나무 숲, 목초지 | 벚꽃 검귀 하쿠렌 | 10 | `aetherfall:pagoda` |
| 재앙의 요새 | 네더 황무지, 진홍빛 숲, 현무암 삼각주 | 재앙의 군주 이그니스 | 12 | `aetherfall:infernal` |

메뉴에서 소환하는 타락한 파수꾼(레벨 3)까지 보스는 모두 13종입니다.

- 공격 범위가 바닥에 먼저 표시되는 보스전, 투사체, 충격파, 2페이즈
- 정예 몬스터 5종
- 왼손에 드는 부적 13종과 교환 재료인 별의 파편
- 던전 지도와 업적

`/trigger af`로 메뉴를 엽니다.

## 서버 테스트

Actions 탭의 **Forge server test**는 최신 jar를 Forge 서버에 넣어 로딩 오류를 확인합니다. 실행할 때 [Minecraft EULA](https://aka.ms/MinecraftEULA)에 동의해야 합니다.

## 출처

- 산채, 첨탑, 묘지, 균열의 성채 구조물: [Bygone Nether](https://github.com/izofar/bygone-nether) (izofar), `1.20.1-legacy-forge` 브랜치, MIT
- 왕의 대성채 구조물: [It Takes a Pillage](https://github.com/izofar/takes-a-pillage) (izofar), `1.19.2` 브랜치, MIT
- 부적 아이콘과 보스 효과음: [Embers Rekindled](https://github.com/DaedalusGame/EmbersRekindled), MIT

라이선스 전문은 jar 안의 `META-INF/THIRD_PARTY_NOTICES.txt`에 있습니다.

## 라이선스

위 출처의 자료를 제외하고 All Rights Reserved
