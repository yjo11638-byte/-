# Aetherfall | 별빛의 서약 — 마법사 0.18 소스

Minecraft Java 26.2 (Fabric)용입니다. 내려받아 바로 쓰는 파일과 안내는 [main 브랜치의 0.18 폴더](https://github.com/yjo11638-byte/-/tree/main/releases/Aetherfall-Mage/0.18)에 있습니다.

- 필요한 것: Minecraft 26.2, Fabric Loader 0.20.1 이상, Fabric API 0.161.2+26.2 이상, Java 25
- 빌드: `gradlew.bat build`(Windows) 또는 `sh gradlew build` → `build/libs/Aetherfall-0.8.1-mage.18+26.2.r1.jar`

| 폴더 | 내용 |
|---|---|
| `src/main` | 규칙, 서버, 데이터팩. 마법의 수치는 `src/main/resources/mage_rules.properties`에 있습니다 |
| `src/client` | 화면, 셰이더, 소리, 키 입력 |
| `src/test` | 주문 1,554개의 규칙 시험, 26.2의 실제 파서로 명령어, 구조물, 전리품, 월드 생성, 모델을 읽어 보는 검사 |
| `tools` | 소리와 장식을 만드는 스크립트, 콤보를 찾는 계산기, 시험용 모드 |
| `Atelier` | 수호신의 블렌더 원본과 동작을 만드는 스크립트 |

`vow.bin`(수호신의 동작)은 `python -I Atelier/motion.py out=src/client/resources/assets/aetherfall/genesis`로 다시 만듭니다. 다른 버전에 합치는 방법은 [Changes.md](https://github.com/yjo11638-byte/-/blob/main/releases/Aetherfall-Mage/0.18/Changes.md#다른-버전과-합칠-때)에 있습니다.

던전 구조물 일부: Bygone Nether, It Takes a Pillage (izofar, MIT). 부적 아이콘과 보스 소리: Embers Rekindled (MIT). 전문은 `META-INF/THIRD_PARTY_NOTICES.txt`.
