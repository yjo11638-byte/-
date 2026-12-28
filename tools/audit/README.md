# 전투 결과 비교 도구

Outcomes.java는 클라이언트를 띄우지 않고 배포 JAR의 ArcaneWorld와 Grimoire를 직접 호출한다. 동일한 프로그램을 두 버전의 클래스 경로에서 각각 실행한다. Java 25에서 프로젝트와 같은 Minecraft 본체 및 런타임 라이브러리, 대상 Aetherfall JAR를 클래스 경로에 한 벌만 넣는다. 출력 폴더를 클래스 경로 맨 앞에 추가해 다음처럼 실행한다.

    javac -proc:none -encoding UTF-8 -cp <classpath> -d classes Outcomes.java
    java -cp "classes;<classpath>" yj.aetherfall.Outcomes result.csv map

map을 붙이면 result.csv.paths에 시전 동작과 판정 선분이 추가된다. 순서대로 서버 틱, 단계 인덱스, 이벤트 번호, 시작 X/Z, 방향 벡터 X/Z, 플래그다. 좌표는 블록당 20단위이며 29는 타격, 30은 동결 저장이다. 29와 30의 마지막 값은 반폭의 8배다. 코드와 0~2 사이 배치 번호를 인자로 주면 그 한 전투의 진행을 출력한다. 예를 들어 2136 1은 11마리 배치다.
