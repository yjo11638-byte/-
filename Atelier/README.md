# 창세 이전 · 아이온의 원본

Blender 4.5.3 LTS에서 `Aion.blend`를 엽니다. 1 단위는 1블록입니다. 초당 30프레임으로 1~450프레임에 15초의 동작이 들어 있습니다. 재생에는 추가 애드온이나 스크립트 실행이 필요 없습니다. 기본 카메라는 Convergence입니다. 형태만 살피려면 Heraldry, Crown, Rite 카메라를 사용하세요.

| 볼 부분 | 구간 | 동작 |
| --- | --- | --- |
| 손가락 | 88~147 | 손이 두 겹의 균열을 붙잡고 엄지부터 힘을 건다 |
| 얼굴 | 135~157 | 두 가면판 `lancetL`, `lancetR`이 벌어지고 관측륜 속 검은 눈이 드러난다 |
| 날개와 흉갑 | 157~200 | 경추가 고개를 숙이고 좌우 세 겹의 날개가 시차를 두고 펼쳐진다 |
| 장악 | 207~268 | 두 손바닥을 태양으로 돌려 손가락을 접는다. 천체 고리가 하나의 축을 이룬다 |
| 귀환 | 365~449 | 팔과 날개가 해체되고 광륜이 시전자에게 돌아간다 |

## 원본과 게임의 관계

- `forge.py`가 금속·흑요석·상아색 판, 관절, 날개, 광륜, 장식과 천체를 구성합니다. 전체는 67개 메시 파트와 15개 재질입니다. 메시를 수정한 뒤에는 오브젝트 모드에서 저장하세요. 이름과 계층, `genesis_order`, `genesis_bind`, 재질의 `genesis_emission`을 유지합니다.
- `motion.py`가 관절 50개의 회전과 원점, 균열과 손의 접점, 검은 태양과 고리, 시선과 카메라 경로를 계산합니다. `vow.bin`에는 0초와 15초를 포함한 451개 표본이 있습니다. 게임에서는 표본 사이를 보간합니다. 동작을 바꾸려면 이 파일의 계산을 변경하고 Blender와 게임용 데이터를 함께 갱신하세요. Blender에서만 바꾼 키프레임은 게임에 전달되지 않습니다.
- `firmament.py`와 `fracture.py`가 하늘 텍스처와 균열의 선을 만들고 `mirror.py`가 장면을 쪼갤 579개 유리 면을 구성합니다. 게임의 `mirror.vert`와 `mirror.frag`가 그 순간의 화면을 각 조각에 붙입니다. [음향은 별도 노트](Sound/README.md)에 정리했습니다.
- 게임에서는 지형 깊이, 조명, 중력 렌즈, 블룸, 붕괴와 화면 파편화를 실시간으로 계산합니다. Blender의 조명, 관찰용 배경과 암석, 펼쳐 놓은 균열은 작업용입니다. 최종 화면은 게임 캡처를 기준으로 확인하세요.

## 수정과 검증

아래 명령은 소스 묶음 최상위에서 실행합니다. Blender 실행 파일이 경로에 있어야 합니다. 외부 Python은 3.12 및 NumPy로 검증했습니다.

메시를 수동 편집한 경우 아래와 같이 내보냅니다. `-- --target 다른파일.bin`을 추가하면 임시 파일에 쓸 수 있습니다.

```powershell
blender -b Atelier/Aion.blend --python-exit-code 3 -P Atelier/export_temple.py
```

전체를 다시 생성할 때는 원본을 복사하고 작업하세요. 아래 명령은 `Aion.blend`와 `Genesis/assets`를 다시 씁니다. 수동 편집본에는 실행하지 마세요.

```powershell
python -I Atelier/firmament.py
python -I Atelier/fracture.py
python -I Atelier/mirror.py
python -I Atelier/motion.py
blender -b --factory-startup --python-exit-code 3 -P Atelier/forge.py
python -I Atelier/Sound/mix.py
```

게임용 리소스에 반영하고 주요 키프레임과 바이너리를 검사합니다. `verify_scene.py`는 원본 계층과 내장된 생성 스크립트의 일치도 확인합니다. `verify_assets.py`는 파트 순서와 관절 회전, 무음 구간을 검사합니다.

```powershell
Copy-Item Genesis/assets/* Aetherfall/src/client/resources/assets/aetherfall/genesis/ -Force
blender -b Atelier/Aion.blend --python-exit-code 3 -P Atelier/verify_scene.py
python -I Atelier/verify_assets.py --track
```

`Aetherfall`을 다시 빌드해야 새 리소스가 게임에 들어갑니다. 빌드한 JAR은 `verify_assets.py --jar 파일경로`로, 같은 메시의 별도 내보내기는 `--mesh 파일경로`로 검사할 수 있습니다. 피해와 붕괴 시각을 조절할 때에는 `motion.py`, `Cue.java`, `Authority.IMPACT`, `Sound/mix.py`의 기준을 함께 맞춥니다.

