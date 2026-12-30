# 전투 결과 비교 도구

Outcomes.java는 클라이언트를 띄우지 않고 배포 JAR의 ArcaneWorld와 Grimoire를 직접 호출한다. 동일한 프로그램을 두 버전의 클래스 경로에서 각각 실행한다. Java 25에서 프로젝트와 같은 Minecraft 본체 및 런타임 라이브러리, 대상 Aetherfall JAR를 클래스 경로에 한 벌만 넣는다. 출력 폴더를 클래스 경로 맨 앞에 추가해 다음처럼 실행한다.

    javac -proc:none -encoding UTF-8 -cp <classpath> -d classes Outcomes.java
    java -cp "classes;<classpath>" yj.aetherfall.Outcomes result.csv map

map을 붙이면 result.csv.paths에 시전 동작과 판정 선분이 추가된다. 순서대로 서버 틱, 단계 인덱스, 이벤트 번호, 시작 X/Z, 방향 벡터 X/Z, 플래그다. 좌표는 블록당 20단위이며 29는 타격, 30은 동결 저장이다. 29와 30의 마지막 값은 반폭의 8배다. 코드와 0~2 사이 배치 번호를 인자로 주면 그 한 전투의 진행을 출력한다. 예를 들어 2136 1은 11마리 배치다.

## 궁극기까지의 콤보

K 목록의 1부터 0까지 콤보 10개는 Fight.java로 찾았다. Arena.java가 상대를 흉내 낸다. 계속 다가오는 보스 하나, 흩어진 11마리, 모인 19마리, 35칸 밖에서 움직이는 6마리다. Route.java는 주문 1,554개의 피해, 적이 때릴 수 없는 시간, 적이 묶여 있는 시간을 재서 50점까지의 순서 후보를 만든다. Fight.java는 후보마다 전투 전체를 게임 규칙으로 돌려 목적에 맞는 점수로 고른다. 목적과 점수는 Fight.java의 Goal에 있고 순서는 Combo.java의 목록과 같다. Combo.java를 함께 컴파일한다.

    java -cp "classes;<classpath>" yj.aetherfall.Fight search 60 orders.txt FAST HOLD
    java -cp "classes;<classpath>" yj.aetherfall.Fight cross orders.txt 1
    java -cp "classes;<classpath>" yj.aetherfall.Fight show
    java -cp "classes;<classpath>" yj.aetherfall.Fight judge 40
    java -cp "classes;<classpath>" yj.aetherfall.Fight matrix 10

- search는 목적마다 정한 초만큼 찾아 orders.txt에 덧붙인다. -Dseed=2처럼 씨앗을 바꾸면 다른 곳에서 시작한다.
- cross는 그 파일의 모든 순서를 모든 목적에 대어 본 뒤 예비 주문까지 채운다. 씨앗을 바꾼 결과 두 벌을 한 파일로 이어 넣으면 둘 중 나은 순서가 남는다. 끝에 `FAST`처럼 목적을 적으면 그것만 한다.
- show는 모두 준비된 상태에서 시작한 전투를 잰다. judge는 손이 느리고 여덟 번에 한 번 빗나가는 전투다. matrix는 콤보마다 다른 상황에서도 돌려 제 상황에서 가장 나은지 본다. 파일을 주지 않으면 셋 다 Combo.java의 콤보를 잰다. judge와 matrix에는 조준이 8도까지 흔들리고 7틱까지 늦는 전투도 섞인다.
- orders.txt는 `FAST: 4111 2222 1411` 같은 줄로 된 파일이다.

### 능력치

Combo.java의 콤보마다 순서가 두 가지 있다. 앞의 것은 능력치가 없는 마법사, 뒤의 것은 여섯 가지가 모두 100인 마법사에게 맞춘 것이다. 최대 마나가 `Combo.GROWN`(200)에 이르면 뒤의 것을 쓴다. show, judge, matrix도 능력치에 맞는 쪽을 잰다.

| 옵션 | 뜻 |
| --- | --- |
| `-Dgrown=100` | 능력치 여섯 가지가 모두 100인 마법사. 처음 값은 0이다 |
| `-Dstats=100,0,100,0,0,0` | 정신력, 주문력, 주문 가속, 잔향, 전이, 각인을 따로 정한다 |
| `-Ddash=back` | 허수보행을 늘 뒤로 쓴다. `ahead`는 앞, `side`는 옆이다 |
| `-Ddash=wise -Dwise=20` | 가장 가까운 적이 20칸보다 멀면 앞으로, 아니면 뒤로 쓴다 |
| `-Dban=[45]+` | 후보에서 뺄 주문의 정규식. 처음 값은 허수보행과 통로만 있는 주문이다. 이런 주문은 피할 적이 바로 앞에 있어야만 점수를 준다 |
| `-Dpace=.45` | 50점까지 걸리는 시간이 능력치 0일 때보다 얼마나 짧은지 |
| `-Dtop` `-Dearly` `-Dburst` | 상황 넷의 피해를 나눌 기준. 능력치에 따라 피해가 커지는 만큼 함께 키운다 |

능력치 100의 순서는 아래 값으로 찾았다.

    -Dgrown=100 -Ddash=wise -Dwise=20 -Dpace=.45 -Dtop=455,3750,6250,2020 -Dearly=11500,115000,195000,1 -Dburst=12000,118000,200000,1

## 평소 사냥 콤보

K 목록의 마지막(-)은 Hunt.java로 찾았다. 세 마리에서 여섯 마리까지의 무리를 75초 동안 차례로 상대하고, 적에게는 실제로 줄어드는 체력이 있다. 약한 몹, 보통 몹, 단단한 몹, 섞인 무리에서 1분에 쓰러뜨린 수를 재서 고른다. 자리를 옮기는 4와 5, 머리 위가 트여야 하는 7은 빼고 찾는다. 마지막 주문을 쓴 뒤 5초가 지나면 첫 주문부터 다시 시작하므로 네 번째 이후의 주문은 거의 쓰이지 않는다. 그래서 셋이면 충분하다.

    java -cp "classes;<classpath>" yj.aetherfall.Hunt best 25 2 4
    java -cp "classes;<classpath>" yj.aetherfall.Hunt tell "111 33 211" "1 2 3 1 6"
    java -cp "classes;<classpath>" yj.aetherfall.Hunt ways

-Dlife=.5 는 적의 체력에 배수를 건다. 능력치가 100이면 몹이 빨리 쓰러지므로 이 값으로도 찾아보았다. 가장 나은 것과 지금 콤보의 차이가 2%여서 순서를 바꾸지 않았다. best의 숫자는 길이마다 찾을 초, 가장 짧은 길이, 가장 긴 길이다. tell은 정한 순서를 재고, ways는 궁극기 콤보로 사냥한 결과를 잰다.

## 그 밖의 도구

- Reach.java는 콤보 10개의 평균 피해를 네 상황에서 잰다. -Dset=s1.halfWidth=1.25처럼 규칙 하나에 배수를 걸어 바꿔 볼 수 있다. 값을 0으로 두면 그 기능이 꺼진다.
- Worth.java는 주문마다 피해, 안전한 시간, 묶는 시간, 점수를 파일로 적는다.
- Tally.java는 참격과 검이 몇 번 맞았고 왜 빗나갔는지, 주문이 몇 단계까지 이어졌는지 센다. 계산기와 시험용 게임이 함께 쓴다.
