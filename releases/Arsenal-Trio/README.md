# Arsenal Trio · 마인크래프트 Java 26.2

소드마스터와 창술사를 Aetherfall 마법사와 한 프로필에서 사용하는 Fabric 배포판입니다. 검·창 진행도와 Aetherfall 직업 진행도는 따로 저장됩니다.

## 마법사 0.14 통합본

**[설치 ZIP 다운로드](./Arsenal-Trio-Mage14.zip?raw=true)** · [인게임 영상 35초 · 무음](./Arsenal-Trio-Mage14-Preview.mp4?raw=true) · [마법사 소스와 Blender 원본](./Arsenal-Trio-Mage14-Source.zip?raw=true) · [SHA-256](./Mage14-SHA256SUMS.txt)

Java 25, Minecraft 26.2, Fabric Loader 0.20.1, OpenGL 환경에서 사용하세요. 월드와 설정을 백업하고 서버와 모든 클라이언트에서 기존 Arsenal, Aetherfall, Fabric API 파일을 빼고 ZIP의 mods 폴더 안에 있는 세 파일을 넣으세요. Arsenal 1.1.1은 아래 1.1.0의 의존 버전과 버전 표기만 갱신한 호환 빌드입니다. 기존 javaagent 옵션은 제거하세요.

- 마법사로 일식의눈을 들고 V로 전투 모드를 켭니다. 관리자는 /genesis fill 로 즉시 충전하고 7로 시전할 수 있습니다. 쿨타임은 유지됩니다.
- J 또는 /mage stats 로 정신력, 주문력, 주문 가속, 잔향, 전이, 각인을 강화할 수 있습니다. 마법 처치 시 일반 적 1점, 보스 5점을 받습니다.
- 비와 뇌우 중 창세 이전의 시야를 개선하고, 차원절개와 천체병장 등 스킬 사거리와 명중 판정을 넓혔습니다. 영상에는 강한 섬광과 시점 이동이 있습니다.
- 상세 설정, 설치 안내, 워든 비교 실측은 ZIP의 README.md와 Verification.md에 있습니다. 키 충돌은 아래 5번을 참고하세요.

## 이전 버전 설치 · 마법사 0.13 전용

1. Java 25와 Minecraft 26.2용 Fabric Loader 0.20.1을 준비하고 별도 게임 폴더를 지정하세요. 기존 월드를 옮길 때는 먼저 백업하세요.
2. [Arsenal 월드 생성 수정판 다운로드](./Arsenal-Trio-WorldFix-26.2.jar?raw=true)와 [마법사 배포 묶음 다운로드](../Aetherfall-Mage/Aetherfall-Play.zip?raw=true)를 받으세요.
3. 마법사 ZIP의 mods 폴더에서 두 JAR을 꺼내 Arsenal과 함께 새 게임 폴더의 mods에 넣으세요.

| 필요한 파일 | 용도 |
| --- | --- |
| Arsenal-Trio-WorldFix-26.2.jar | 소드마스터와 창술사 |
| Aetherfall-0.8.1-mage.13+26.2.jar | 마법사를 포함한 Aetherfall RPG |
| fabric-api-0.161.2+26.2.jar | Fabric API |

4. 다른 Arsenal이나 Aetherfall 버전은 함께 넣지 마세요. 이전 검·창 프로필의 javaagent 옵션은 사용하지 않습니다. 그래픽 백엔드는 OpenGL로 설정하세요.
5. 키 설정에서 Aetherfall의 R키 동작을 U로 옮기고, G 빠른 동작과 X 도구 모음 불러오기를 다른 키로 변경하세요.

## 시작하기

- 직업책을 들고 우클릭해 마법사를 선택하세요. 일식의눈을 들고 V로 전투 모드를 켭니다. [주문 조합과 육성 안내](../Aetherfall-Mage/README.md)
- 채팅에 `/arsenal join`을 입력하면 검과 창을 받습니다. 주 손의 무기를 바꿔 직업을 전환하세요.

| 무기 | 기술 | 궁극기 | 일람 또는 추천 |
| --- | --- | --- | --- |
| 전용 검 | Z, X, G | R | B |
| 전용 창 | Z, X, G | R | B |
| 일식의눈 | 1~6 | 7 | K |

## 수정 및 확인 범위

초기화 충돌을 수정하고 중복 리소스 팩 등록을 제거했습니다. 별도 테스트 폴더에서 세 모드를 함께 실행해 조합법과 발전 과제 로딩 후 새 세계 설정 화면에 진입하는 것을 확인했습니다. 월드 생성 완료와 세 직업의 실제 전투는 아직 검증하지 않았습니다.

## 개발 자료

[검·창 소스와 리소스](source) · [파일별 SHA-256](SHA256SUMS.txt)

Windows에서 이 저장소를 내려받은 뒤 이 폴더에서 아래 명령을 실행합니다. JDK 경로와 FabricVersion은 설치한 JDK 25 폴더와 .minecraft/versions 안의 Fabric 버전 폴더 이름에 맞추세요.

```powershell
powershell -ExecutionPolicy Bypass -File .\source\build.ps1 -Jdk "C:\Java\jdk-25" -FabricVersion "fabric-loader-0.20.1-26.2"
```

결과물은 source/Arsenal-26.2.jar입니다. 배포 JAR 대신 사용할 수 있습니다.

### 제작 과정 자료

아래 자료는 검·창 개별 버전의 작업 파일과 렌더링 영상입니다. 통합판 플레이 녹화와는 차이가 있습니다.

- 소드마스터 [Blender 작업본 IV](art/Azure-IV.blend?raw=true) · [기술 영상 VIII](art/Skills-VIII.mp4?raw=true)
- 창술사 [황금 뇌룡 Blender 작업본](art/Raijin2.blend?raw=true) · [꼬리와 카메라 수정 영상](art/Raijin2.mp4?raw=true)