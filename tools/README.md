# 마법사 개발 자료

## 재빌드

Java 25를 사용한다. Windows에서는 프로젝트 루트에서 `.\gradlew.bat clean build`, macOS와 Linux에서는 `./gradlew clean build`를 실행한다. 결과물은 `build/libs/Aetherfall-0.8.1-mage.18+26.2.r1.jar`다. `-sources.jar`는 게임에 넣지 않는다. Minecraft와 Fabric 라이브러리는 Gradle이 내려받는다.

동일한 JAR을 재현하려면 새 폴더에서 아래 두 명령을 순서대로 실행한다. 이 프로젝트에서 사용한 Loom 1.20.2는 첫 빌드에서 `META-INF/MANIFEST.MF`의 `Fabric-Loom-Client-Only-Entries` 항목을 생략하는 경우가 있었다. 첫 빌드로 만들어진 파일 목록을 두 번째 빌드의 설정 단계에서 다시 읽게 한다. 오프라인 캐시에 모든 의존성이 있으면 양쪽에 `--offline`을 추가할 수 있다.

```powershell
.\gradlew.bat clean build
.\gradlew.bat --no-configuration-cache clean build
Get-FileHash '.\build\libs\Aetherfall-0.8.1-mage.18+26.2.r1.jar' -Algorithm SHA256
```

검증 당시 결과는 `5a5ca7e1ee7901af9b1ddad51f32512011da6350c64cefda905a80c37753960e`였다. 원본의 `loom_version=1.20-SNAPSHOT` 설정을 유지했으므로 다른 시점에 내려받는 빌드 도구의 버전도 확인한다. Git으로 내려받은 소스는 줄바꿈 문자가 바뀌어 해시가 다를 수 있다.

- `.\gradlew.bat test --tests "*GrimoireTest"`로 1,548개 비용과 쿨타임, 중복·부분 충전, 레벨별 주문력, 창세 이전이 같은 레벨 보스를 한 번에 쓰러뜨리고 최종 보스는 남기는지, 예전 설정 파일의 갱신을 확인한다.
- `.\gradlew.bat test --tests "*ArcaneTest"`로 공통 물리, 증식, 중단, 환급과 한도를 확인한다. `everyLinkGoesOn`과 `everyLinkGoesOnOnTheGround`는 1,554개 조합을 적과의 거리 열 가지에서 끝까지 이어지는지 본다. 뒤의 것은 바닥이 있는 경우다. `links`는 통로가 베는 피해를 본다.
- `.\gradlew.bat test --tests "*GrowthTest"`로 능력치의 저장과 되돌리기, 마력 과부하와 쿨타임의 시간, 잔향이 잔향을 부르지 않는 것, 1,554개 조합의 잔향을 확인한다. `curves`는 점수별 수치를 `build/growth.csv`에, `sustained`는 과부하 15초 안에 다시 모을 수 있는 점수를 `build/rotation.csv`에 적는다.
- `.\gradlew.bat test --tests "*WoundTest"`로 취약, 되감기, 붕괴의 피해와 시각을 확인한다. 되돌아온 피해가 다시 세어지지 않는 것, 다른 플레이어의 피해도 함께 쌓이는 것, 날아가는 도중에 방향이 바뀌지 않는 것, 조준이 흔들릴 때의 명중도 여기에 있다.
- `.\gradlew.bat test --tests "*LoadTest"`로 원래 프로젝트의 등록, 파서, 네트워크, 모델 로딩을 확인한다.
- 검증 기준표 `src/test/resources/expected.tsv`는 Claude의 v0.4 JSON에서 추출했다. 열 순서는 코드, 총 마나, 1~6의 쿨타임 틱, 누적 최대 객체 수, 최대 후속 횟수, 단일 대상 이론 피해다. 테스트는 이 가운데 코드, 비용, 쿨타임과 객체 상한을 참조한다. 마지막 피해 열은 설계 v0.4의 값이며 v0.5부터의 피해 조정은 반영하지 않았다.
- `art.py`는 Python 3.12, Pillow, NumPy와 ffmpeg를 이용한다. 이미 생성된 게임 에셋이 들어 있어 일반 빌드에는 필요 없다. 원본 효과음 `firmament.wav`를 읽어 12개 단발 효과음과 아이콘, 언어 키를 만든다.
- `foley.py`는 기본기의 효과음 10개(`astral_11`~`16`, `20`, `24`~`26`)를 만든다. `art.py`가 같은 파일을 옛 소리로 덮어쓰므로 `art.py`를 다시 실행했다면 그 뒤에 실행한다. NumPy와 ffmpeg가 필요하다.
- `links.py`는 조합의 소리를 만든다. `link_11`~`66`은 뒤 스킬의 소리에 앞 스킬의 음색, 박자, 시작을 입힌 36개이고, `note_1`~`6`은 스킬마다 하나씩인 음이다. `foley.py`의 결과를 읽으므로 그 뒤에 실행한다.
- `fuse.py`는 3~4단에서 몸체가 한 점으로 모이는 소리 `gather`와 터지는 소리 `fuse`, 각인이 터지는 소리 `seal`을 만든다. `links.py` 뒤에 실행한다. 음 자체는 `note_1`~`6`이고 게임이 터지는 순간에 화음으로 함께 울린다.
- `omen.py`는 방패가 깨지는 소리 `crack`, 시계 눈금 `tick`, 바늘이 되감기는 소리 `rewind`, 시계가 깨지는 소리 `shatter`, 붕괴 `collapse`를 만든다. `fuse.py` 뒤에 실행한다.
- `audit/Outcomes.java`는 클라이언트 없이 배포 JAR의 서버 규칙으로 1,554개 조합의 피해와 판정 선분을 세 배치에서 계산한다. 쓰는 법은 `audit/README.md`에 있다.

## 기본기 1~6

| 파일 | 하는 일 |
|---|---|
| `genesis/Astral.java` | 서버가 보낸 검, 참격, 전개물을 화면에 그린다. 마법마다 `Regalia`의 장식을 부른다. 화면에 오가는 것이 많거나 멀면 단순한 모양으로 바꾼다 |
| `genesis/Regalia.java` | 입체 장식. 날밑과 손잡이, 왕관, 날개, 문틀, 톱니바퀴 받침, 파편을 세계 좌표의 곡면으로 만든다 |
| `genesis/Figure.java` | 3~4단 조합의 몸체 하나. 첫 스킬이 핵, 두 번째가 궤도, 세 번째가 팔, 네 번째가 테두리다(`core`, `orbit`, `limbs`, `crown`). 뒤에 쓴 스킬은 `lay`에서 앞의 모든 부분을 변형한다. 배색은 `tone`, 한 점으로 모였다 터지는 시각은 `drawn`과 `burst`, 문 두 개와 몸체를 잇는 빛은 `tunnel`에 있다. 서버는 몸체의 자리와 단계를 31번 개체 하나로 보낸다 |
| `genesis/Lineage.java` | 2단 조합의 모습. 앞 스킬의 잔해가 다음 스킬로 바뀌는 통로 36가지(`passage`), 앞 단계가 전개물과 참격과 검에 남기는 표식(`rings`, `echoes`, `wake`), 시전할 때 펼쳐지는 조합의 문장(`seal`). 모두 조합의 숫자에서 계산하며 따로 그린 예외는 없다 |
| `genesis/Omen.java` | 취약의 깨진 방패, 되감기의 시계, 특이점이 삼킨 피해만큼 도는 돌, 붕괴의 폭발. 모두 `tools/relics`의 블렌더 모형이다 |
| `refraction.frag` | 특이점의 중력 렌즈, 시계와 톱니바퀴, 문 너머의 풍경, 깨지는 유리, 참격이 가른 틈 |
| `yj/aetherfall/SpellPose.java` | 마법별 1인칭 손동작과 3인칭 몸동작 |

궁극기 시전자의 화면에서는 균열이 시작되는 8.9초부터 폭발 직후인 11.5초까지 `Rite.blind()`가 참이라 기본기와 손을 그리지 않는다. 다른 플레이어의 화면에서는 계속 그린다. 마법사 HUD는 `Rite.veil()`이 따로 숨긴다. 궁극기를 보는 모든 화면에서 0.84초부터 14.61초까지다.

## 능력치, 각인, 마력 과부하

| 파일 | 하는 일 |
|---|---|
| `yj/aetherfall/Growth.java` | 능력치 여섯 가지의 점수와 거기서 나오는 값. 점수는 상한 없는 정수로 저장한다 |
| `yj/aetherfall/Impact.java` | 마법사의 모든 피해가 지나가는 곳. 전이, 각인, 간직한 피해를 여기서 처리한다. 전이와 각인 폭발은 새 표식을 남기지 않는다 |
| `yj/aetherfall/MageRanks.java` | `/mage stats`, `invest`, `refund`, `grant` 명령 |
| `genesis/Mantle.java` | 표식, 사슬, 각인 폭발, 전이, 광륜과 날개를 언제 어디에 어떤 크기로 놓을지 정한다. 과부하 동안 마법의 색을 바꾸는 `gild`도 여기에 있다 |
| `genesis/Relics.java`, `relic.vert`, `relic.frag` | 블렌더 모형을 그린다. 조각들이 한 점에서 모이고 흩어지는 움직임, 금속과 수정의 재질, 벽에 가려지는 정도를 계산한다 |
| `tools/relics` | 블렌더 원본과 `relics.bin`을 만드는 스크립트 |

서버는 표식을 32번 개체로, 과부하의 장식을 35번 개체로 보낸다. 각인 폭발은 33번, 전이는 34번 섬광이다. 취약은 36번, 되감기의 시계는 37번 개체이고 붕괴는 38번, 되감기의 타격은 39번 섬광이다. 플래그 2048은 과부하에서 쓴 것이라는 뜻이다.

## 취약, 되감기, 붕괴

| 파일 | 하는 일 |
|---|---|
| `yj/aetherfall/ArcaneWorld.java` | 규칙이 모두 여기에 있다. `weaken`이 취약을 걸고, `wounded`가 적이 잃은 체력을 특이점과 시계에 적어 두며, `collapse`와 `rewind`가 되돌려 준다 |
| `mix/LivingEntityFeedback.java` | `hurtServer`에 들어오는 피해에 취약 배율을 곱한다. 플레이어와 플레이어가 부른 것의 피해만 해당한다. `actuallyHurt` 앞뒤의 체력을 비교해 실제로 줄어든 만큼만 `Mage.wounded`에 넘긴다. 그래서 다른 모드의 직업이 준 피해도 함께 쌓인다 |
| `yj/aetherfall/Impact.java` | 되돌아온 피해(`burst`)는 피해 종류가 `aetherfall:wound`다. 방어력과 저항을 이미 거친 값이라 다시 깎지 않고, 다시 쌓지도 않으며, 각인도 남기지 않는다 |

조준은 마법이 떠나는 순간에 한 번만 한다. 맞은 적이 쓰러졌으면 `aim.leap` 안의 다음 적을, 움직이는 적이면 `aim.lead`까지 앞을 겨눈다. 떠난 뒤에는 방향이 바뀌지 않는다. 수치는 모두 `mage_rules.properties`에 있고 `weak.mul=1`, `s6.rewind=0`, `s2.burst=0`과 `s2.burstMost=0`으로 하나씩 끌 수 있다.

## 창세 이전

| 파일 | 하는 일 |
|---|---|
| `genesis/Cue.java` | 모든 시각 기준. 섬광과 피해는 11.0초이고 서버의 `Authority.IMPACT`(220틱)와 같아야 한다. 폭음은 `THUNDER`, 11.35초에 도착한다. 셰이더에는 `//CUES` 자리에 같은 값이 들어간다 |
| `genesis/Vow.java` | `vow.bin`의 동작을 읽어 관절 50개, 블랙홀, 고리, 균열의 진행과 카메라 자리를 계산한다 |
| `mirror.vert`, `mirror.frag` | 시전자의 화면이 579개 면으로 분리되어 수렴한다. 섬광 감소와 관전자 시점에서는 화면 파편화를 건너뛴다 |
| `genesis/Fracture.java` | 화면 전체를 덮는 하나의 균열. 블랙홀의 테두리에서 나와 다시 그 안으로 감겨 들어간다. 다른 플레이어에게는 하늘에 번지는 같은 균열로 보인다 |
| `genesis/Vision.java` | 모델, 하늘, 블랙홀, 렌즈 후처리. 모두가 한 점으로 줄어드는 계산도 여기에 있다 |
| `genesis/Resonance.java`, `SoundVeil.java` | 세 음원의 동기화, 다른 게임 소리의 감쇠와 복구. 재생 속도 보정은 균열 개방 전 최대 1.5%, 그 뒤 최대 0.6%다. 10~11초 구간에 시전자만 완전한 정적을 경험한다 |
| `genesis/Rite.java`, `Studio.java` | 설정과 시전 상태, 카메라와 촬영 |

- 별도 실험 월드에서만 `.genesis-lab` 표식을 두고 JVM에 `-Dgenesis.studio=모드`를 지정한다. 월드 시간, 위치, 날씨를 바꾼다.
- `film`은 전면 3인칭, `firstfilmguide`는 1인칭 촬영이다. 1080p 한 편에 약 3.74 GB가 필요하다. `bench`는 촬영 없이 3회 반복, `distances`는 50·100·200블록, `gentle`은 빛 감소 옵션이다.
- `audio`는 OpenAL의 wave 드라이버로 게임이 실제로 내보낸 소리를 파일에 받는다. `cancel`, `death`, `dimension`, `lost`, `fault`는 완전히 조용한 10.6초에 시전을 끊고 소리가 돌아오는지 본다.
- `live`는 게임을 켜 둔 채 게임 폴더의 `live/go.txt`를 읽어 지정한 시각의 화면을 남긴다. `-Dgenesis.assets=폴더`를 주면 셰이더와 동작 파일을 다시 빌드하지 않고 읽는다.
- 별도 시험 모드의 `-Dmage.lab=partygenesis` 호스트와 `-Dmage.lab=guestgenesis` 게스트 3명으로 7번을 시전한다. 테스트별 전용 폴더, 전용 월드, `.mage-lab` 표식이 필요하다.

## 시험용 모드 소스

0.15의 거리 시험은 호스트에서 `-Dmage.lab=partyrange`, 관전자 세 명은 `-Dmage.lab=guestrange`를 사용한다. 호스트가 로컬 루프백 주소에 연 테스트 포트에 관전자가 접속하면 50, 100, 200블록 지점에 배치된다. 각 화면은 `scene0.rgba`부터 `scene10.rgba`까지 기록된다.

시전 영상 기록용 `negative 이름 30`은 `cut`까지 매 프레임의 RGBA 원본과 시간을 남긴다. 첫 줄이 폭·높이·목표 FPS, 뒤가 나노초인 CSV와 같은 이름의 RAW가 `takes`에 생긴다. 세로를 뒤집어서 사용한다. 1080p에서 18초당 약 4.5GB의 공간이 필요하다. 시험용 폴더에만 사용한다.

`lab/client`와 `lab/server`는 실제 검증에 사용한 **별도 시험 모드**다. 두 폴더는 Aetherfall의 Gradle 소스 세트 밖에 있으며 사용자용 JAR에 들어가지 않는다. 실사용 월드에는 설치하지 않는다.

- 서버 검사는 `server/src`를 Minecraft 26.2, Loader, Fabric API 및 `fabric-gametest-api-v1 4.0.24+4a7fa0819e`와 Aetherfall을 참조해 따로 컴파일한 후 `server/meta`의 메타데이터와 함께 JAR으로 묶는다. Fabric의 GameTest 서버로 `-Dfabric-api.gametest=true -Dfabric-api.gametest.report-file=reports/checks.xml`을 사용했다. 공식 26.2 서버 라이브러리만 사용한 검사다.
- 클라이언트 시험은 `client/src/yj`를 Loader와 Minecraft 26.2 및 Aetherfall을 참조해 따로 컴파일하고 `client/src/assetsmod`의 파일을 시험 JAR 루트에 둔다. 별도 게임 폴더 안에 시험 전용 `saves/GenesisLab`과 빈 표식 파일 `.mage-lab`이 모두 필요하다. `-Dmage.lab=verify`는 전투 시험, `-Dmage.lab=takeArtCinemaFinal`은 기본기 시연 영상의 화면 기록, `-Dmage.lab=balance`는 레벨에 맞는 능력치로 실제 보스 넷과 싸우고 궁극기를 쓰는 시험이다. 촬영용 바닥과 몹을 만들며 마나·쿨타임·점수와 시점을 시험 중에 초기화한다. 이 폴더는 일회용으로 준비한다.
- `-Dmage.lab=live`는 게임을 켜 둔 채 게임 폴더의 `live.txt`를 읽는다. 한 줄에 `틱 명령 인수`를 적는다. `cast 6333`은 시전, `arena`는 표적을 새로 놓기, `film 이름`과 `cut`은 화면 기록(`film 이름 half`는 초당 30장), `reload 폴더`는 셰이더 다시 읽기, `quit`은 종료다. `album 목록 폴더 너비 높이`는 목록의 조합을 차례로 시전해 단계가 모두 살아났는지 적고 정한 순간의 사진을 남긴다. 시점은 `first`, `back`, `front`와 마지막으로 떠난 자리를 비추는 `stay`, 처음 선 자리 뒤에서 보는 `wait`가 있다. `reel 이름 60`은 긴 촬영을 ffmpeg로 바로 압축하며 시전 시각을 기록한다. `boss 16`은 실제 보스를 부르고 `grow 12`는 그 레벨의 마법사로 만든다. `points seal 100 echo 50`은 능력치를 새로 나누고, `surge 300`은 과부하를 300틱 켜고, `seal 136`은 표적에게 그 셋의 각인 폭발을 일으킨다. `follow on 8 7`은 조준을 8도까지 흔들리고 7틱 늦게 따라가게 하고, `tally on`은 마법마다 몇 번 나가 몇 번 맞았는지 센다. `friend 10`은 가짜 플레이어가 모든 적을 한 번씩 때리게 해 다른 사람의 피해가 얼마로 들어가고 얼마나 쌓이는지 적는다. `combo 4`는 K의 콤보를 고르고, `obey on`은 화면에 나오는 주문만 0.5초 뒤에 써서 50점까지 걸린 시간을 적는다. `away on`은 허수보행마다 S를 누르게 하고 `wise 20`은 적이 20칸보다 멀면 W로 바꾼다. `route 2 5111 4434 1111`처럼 쓰면 능력치 600의 순서를 다시 빌드하지 않고 바꿔 본다. 연출을 고칠 때마다 게임을 다시 켜지 않으려고 만들었다. 화면 기록은 LZ4로 압축해 쓰다가 게임을 끝낼 때 원래 크기로 푼다. 1600×900에서 초당 약 170 MB가 나오므로 디스크 여유를 확인한다.
- 파티 검사는 시험 호스트 `-Dmage.lab=party`와 시험 게스트 `-Dmage.lab=guest` 세 개로 진행했다. 시험 호스트는 127.0.0.1의 25649 포트만 사용한다. 인터넷에 공개하거나 일반 프로필에서 실행하지 않는다. 게스트 세 개는 각자 독립된 게임 폴더, 표식과 시험 모드를 사용한다.
- `-Dmage.lab=partymerged` 호스트와 `-Dmage.lab=guestmerged` 게스트 3명은 한 명이 궁극기를 쓰는 내내 친구 셋이 기본기를 이어 쓰는 시험이다. 네 화면을 0.5~0.75초마다 한 장씩 남긴다.
- 호스트에 `-Dmage.lab=partyfinal`을 사용하면 먼저 레벨 1·4·8·13인 네 명이 같은 자리에서 차례로 1번을 써서 각자의 주문력으로 피해가 들어가는지 기록한다. 이어 10회 전투 후 접속 중인 시험 게스트 한 명을 동결 영창 도중 내보내고 서버의 잔류 상태를 기록한다. 게스트는 `-Dmage.lab=guestfinal`로 실행한다.
- 별도 싱글플레이 검사 `-Dmage.lab=verifycycle`은 0점에서 시작해 입력 패킷을 보내고 실제 마나 회복과 스킬 대기 시간을 기다린다. 표적 HP만 매번 채운다. 50점에 도달하면 1인칭에서 7번을 시전하고 주기 초기화와 착지를 기록한다.
- `-Daetherfall.metrics=true`는 100틱 단위 통계 로그를 켠다. 월드별 마법 처리와 직렬화한 연출 페이로드 크기가 포함된다. 같은 Java 프로세스에 있는 클라이언트와 서버의 힙 사용량은 합산 수치다.
