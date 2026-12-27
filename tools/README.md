# 마법사 개발 자료

## 재빌드

Java 25를 사용한다. Windows에서는 프로젝트 루트에서 `.\gradlew.bat clean build`, macOS와 Linux에서는 `./gradlew clean build`를 실행한다. 결과물은 `build/libs/Aetherfall-0.8.1-mage.4+26.2.jar`다. `-sources.jar`는 게임에 넣지 않는다. Minecraft와 Fabric 라이브러리는 Gradle이 내려받는다.

동일한 JAR을 재현하려면 새 폴더에서 아래 두 명령을 순서대로 실행한다. 이 프로젝트에서 사용한 Loom 1.20.2는 첫 빌드에서 `META-INF/MANIFEST.MF`의 `Fabric-Loom-Client-Only-Entries` 항목을 생략하는 경우가 있었다. 첫 빌드로 만들어진 파일 목록을 두 번째 빌드의 설정 단계에서 다시 읽게 한다. 오프라인 캐시에 모든 의존성이 있으면 양쪽에 `--offline`을 추가할 수 있다.

```powershell
.\gradlew.bat clean build
.\gradlew.bat --no-configuration-cache clean build
Get-FileHash '.\build\libs\Aetherfall-0.8.1-mage.4+26.2.jar' -Algorithm SHA256
```

검증 당시 결과는 `031b7e1c25cad7ad419388d6fa21c299effd28b0b45978bf55ddd9f0e904ddd4`였다. 원본의 `loom_version=1.20-SNAPSHOT` 설정을 유지했으므로 다른 시점에 내려받는 빌드 도구의 버전도 확인한다.

- `.\gradlew.bat test --tests "*GrimoireTest"`로 1,548개 비용과 쿨타임, 중복·부분 충전을 확인한다.
- `.\gradlew.bat test --tests "*ArcaneTest"`로 공통 물리, 증식, 중단, 환급과 한도를 확인한다.
- `.\gradlew.bat test --tests "*LoadTest"`로 원래 프로젝트의 등록, 파서, 네트워크, 모델 로딩을 확인한다.
- 검증 기준표 `src/test/resources/expected.tsv`는 Claude의 v0.4 JSON에서 추출했다. 열 순서는 코드, 총 마나, 1~6의 쿨타임 틱, 누적 최대 객체 수, 최대 후속 횟수, 단일 대상 이론 피해다. 테스트는 이 가운데 코드, 비용, 쿨타임과 객체 상한을 참조한다.
- `art.py`는 Python 3.12, Pillow, NumPy와 ffmpeg를 이용한다. 이미 생성된 게임 에셋이 들어 있어 일반 빌드에는 필요 없다. 원본 효과음 `firmament.wav`를 읽어 12개 단발 효과음과 아이콘, 언어 키를 만든다.

## 시험용 모드 소스

`lab/client`와 `lab/server`는 실제 검증에 사용한 **별도 시험 모드**다. 두 폴더는 Aetherfall의 Gradle 소스 세트 밖에 있으며 사용자용 JAR에 들어가지 않는다. 실사용 월드에는 설치하지 않는다.

- 서버 검사는 `server/src`를 Minecraft 26.2, Loader, Fabric API 및 `fabric-gametest-api-v1 4.0.24+4a7fa0819e`와 Aetherfall을 참조해 따로 컴파일한 후 `server/meta`의 메타데이터와 함께 JAR으로 묶는다. Fabric의 GameTest 서버로 `-Dfabric-api.gametest=true -Dfabric-api.gametest.report-file=reports/checks.xml`을 사용했다. 공식 26.2 서버 라이브러리만 사용한 검사다.
- 클라이언트 시험은 `client/src/yj`를 Loader와 Minecraft 26.2 및 Aetherfall을 참조해 따로 컴파일하고 `client/src/assetsmod`의 파일을 시험 JAR 루트에 둔다. 별도 게임 폴더 안에 시험 전용 `saves/GenesisLab`과 빈 표식 파일 `.mage-lab`이 모두 필요하다. `-Dmage.lab=verify`는 전투 시험, `-Dmage.lab=take02`는 화면 기록이다. 촬영용 바닥과 몹을 만들며 마나·쿨타임·점수와 시점을 시험 중에 초기화한다. 이 폴더는 일회용으로 준비한다.
- 파티 검사는 시험 호스트 `-Dmage.lab=party`와 시험 게스트 `-Dmage.lab=guest` 세 개로 진행했다. 시험 호스트는 127.0.0.1의 25649 포트만 사용한다. 인터넷에 공개하거나 일반 프로필에서 실행하지 않는다. 게스트 세 개는 각자 독립된 게임 폴더, 표식과 시험 모드를 사용한다.
- 호스트에 `-Dmage.lab=partyfinal`을 사용하면 10회 전투 후 접속 중인 시험 게스트 한 명을 동결 영창 도중 내보내고 서버의 잔류 상태를 기록한다. 게스트는 `-Dmage.lab=guestfinal`로 실행한다.
- 별도 싱글플레이 검사 `-Dmage.lab=verifycycle`은 0점에서 시작해 입력 패킷을 보내고 실제 마나 회복과 스킬 대기 시간을 기다린다. 표적 HP만 매번 채운다. 50점에 도달하면 1인칭에서 7번을 시전하고 주기 초기화와 착지를 기록한다.
- `-Daetherfall.metrics=true`는 100틱 단위 통계 로그를 켠다. 월드별 마법 처리와 직렬화한 연출 페이로드 크기가 포함된다. 같은 Java 프로세스에 있는 클라이언트와 서버의 힙 사용량은 합산 수치다.

