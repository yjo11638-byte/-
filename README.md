# Aetherfall | 별빛의 서약

마인크래프트 26.2(Fabric)와 1.20.1(Forge)용 판타지 RPG 모드입니다. 열 가지 전투 계열과 무기별 고유 기술, 보스 던전, 정예 몬스터, 부적을 추가합니다.

- 제작자: YJ

| 마인크래프트 | 버전 | 필요한 것 | 내려받기 |
|---|---|---|---|
| 26.2 | 0.8.0 | Fabric Loader 0.20.1 이상, Fabric API 0.161.2+26.2 이상, Java 25 | [Aetherfall-26.2-Fabric-0.8.0.jar](releases/Aetherfall-26.2-Fabric-0.8.0.jar) |
| 26.2 | 0.8.1 (새 마법사) | 위와 같음, 그래픽은 OpenGL | [마법사 안내와 내려받기](releases/Aetherfall-Mage) |
| 1.20.1 | 0.7.0 | Forge 47.x | [Aetherfall-1.20.1-0.7.0.jar](releases/Aetherfall-1.20.1-0.7.0.jar) |

## 마법사

![마법 여러 개가 하나의 주문으로 합쳐지는 모습](releases/Aetherfall-Mage/Images/Fusion.webp)

열 가지 직업 중 하나로, **마법 여섯 개를 이어 하나의 주문으로 만들어 싸웁니다**. 숫자 1~6을 최대 네 개까지 순서대로 누르면 마법이 따로따로 나가지 않고 한 몸으로 합쳐져 터집니다. 순서만 바꿔도 다른 주문이 되어 모두 1,554가지입니다.

- 참격, 블랙홀, 날아가는 검, 순간이동, 차원문, 시간 정지를 마음대로 섞습니다.
- 몸은 약하지만 피해는 열 직업 중 가장 큽니다.
- 여러 가지 주문으로 싸워 50점을 모으면 궁극기 **창세 이전**을 쓸 수 있습니다. 하늘을 찢고 나온 거대한 수호신이 블랙홀을 돌리고, 모든 것이 한 점으로 모였다가 터집니다.
- 마법사만의 능력치 여섯 가지를 상한 없이 키울 수 있습니다.

![창세 이전의 여섯 장면](releases/Aetherfall-Mage/Images/Genesis.jpg)

이 마법사는 0.8.1에 들어 있습니다. 0.8.0에도 마법사가 있지만 기술이 다른 예전 모습입니다. **[자세한 안내와 내려받기](releases/Aetherfall-Mage)**

## 설치 (26.2)

1. Minecraft 26.2용 [Fabric Loader](https://fabricmc.net/use/)를 설치합니다.
2. 26.2용 Fabric API와 `Aetherfall-26.2-Fabric-0.8.0.jar`를 `.minecraft/mods` 폴더에 함께 넣습니다.
3. Fabric 프로필로 실행하고 새 월드를 만듭니다. 1.20.1 월드를 그대로 여는 것은 확인하지 않았습니다.

26.2용 0.8.0은 자동 검사(명령어, 구조물, 전리품, 월드 생성, 모델)만 통과했고 아직 실제 게임에서 테스트하지 않았습니다. 소스는 [`fabric-26.2`](https://github.com/yjo11638-byte/-/tree/fabric-26.2) 브랜치에 있습니다.

0.8.0에는 균열의 문으로 들어가는 특수 차원 **별내림 땅**과 그곳에만 나오는 몬스터, 보스가 추가되었습니다.

## 설치 (1.20.1)

1. Minecraft 1.20.1용 Forge 47.x를 설치합니다.
2. [Aetherfall-1.20.1-0.7.0.jar](releases/Aetherfall-1.20.1-0.7.0.jar)를 내려받습니다.
3. 파일을 `.minecraft/mods` 폴더에 넣고 Forge 프로필로 실행합니다.

모드 파일은 한 버전만 넣어야 합니다. 이전 버전은 [releases](releases) 폴더에 있습니다.

## 던전과 보스

1.20.1용 0.7.0도 데이터 검사만 마쳤고 아직 실제 게임에서 테스트하지 않았습니다. 기존 월드는 백업한 뒤 사용하세요. 던전은 새로 생성되는 땅에만 나타납니다.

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

메뉴에서 소환하는 타락한 파수꾼(레벨 3)까지 보스는 13종이고, 26.2판에는 별내림 땅의 보스가 더 있습니다.

- 공격 범위가 바닥에 먼저 표시되는 보스전, 투사체, 충격파, 2페이즈
- 정예 몬스터 5종
- 왼손에 드는 부적 13종과 교환 재료인 별의 파편
- 던전 지도와 업적

`/trigger af`로 메뉴를 엽니다.

## 서버 테스트

Actions 탭의 **Forge server test**는 1.20.1용 jar를 Forge 서버에 넣어 로딩 오류를 확인합니다. 실행할 때 [Minecraft EULA](https://aka.ms/MinecraftEULA)에 동의해야 합니다.

## 출처

- 산채, 첨탑, 묘지, 균열의 성채 구조물: [Bygone Nether](https://github.com/izofar/bygone-nether) (izofar), `1.20.1-legacy-forge` 브랜치, MIT
- 왕의 대성채 구조물: [It Takes a Pillage](https://github.com/izofar/takes-a-pillage) (izofar), `1.19.2` 브랜치, MIT
- 부적 아이콘과 보스 효과음: [Embers Rekindled](https://github.com/DaedalusGame/EmbersRekindled), MIT

라이선스 전문은 jar 안의 `META-INF/THIRD_PARTY_NOTICES.txt`에 있습니다.

## 라이선스

위 출처의 자료를 제외하고 All Rights Reserved
