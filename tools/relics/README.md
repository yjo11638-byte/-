# 각인, 전이, 마력 과부하, 취약, 되감기, 붕괴의 모형

블렌더 4.5.3으로 만든 모형 21개다. 도형은 모두 `relics.py`가 만들고 외부 모델은 쓰지 않았다.

| 모형 | 쓰이는 곳 |
|---|---|
| `rift` `hole` `arms` `wings` `gate` `dial` `dawn` | 마법 1~7이 각인 폭발에서 맡는 몸. 셋이 겹쳐 폭발 하나가 된다 |
| `coin` `link` | 적에게 남는 표식과 표식 두 개를 잇는 사슬 |
| `soul` `shards` | 전이되는 피해, 모이고 흩어지는 파편 |
| `mantle` | 마력 과부하의 부서진 광륜과 날개 |
| `ward` `wardl` `wardr` `wardc` | 취약의 방패. 온전한 것, 갈라진 왼쪽과 오른쪽, 가운데에 박힌 별 |
| `clock` `handl` `hands` | 되감기의 시계와 긴바늘, 짧은바늘 |
| `nova` `mote` | 붕괴의 결정 폭발, 특이점 둘레를 도는 돌 |

```powershell
blender -b --factory-startup --python-exit-code 3 --python relics.py -- --target relics.bin --blend Relics.blend
```

7초쯤 걸린다. `relics.bin`을 `src/client/resources/assets/aetherfall/genesis/`에 넣고 다시 빌드한다. `--render 폴더`를 붙이면 모형마다 사진을 남기고, `--only coin,link`처럼 일부만 고를 수도 있다. 같은 모형이라도 내보낼 때마다 꼭짓점 몇 개가 달라져 파일의 해시는 매번 다르다.

`export_relics.py`는 `relics.bin`의 형식을 정한다. 모형마다 자세한 것과 가벼운 것 두 벌을 넣고, 빛이 드는 정도를 꼭짓점에 미리 계산해 둔다. 게임에서는 `genesis/Relics.java`가 읽어 `relic.vert`와 `relic.frag`로 그리고, 언제 어디에 무엇을 놓을지는 `genesis/Mantle.java`와 `genesis/Omen.java`가 정한다.

`join_relics.py`는 이미 있는 `relics.bin`에 새로 내보낸 모형만 덧붙인다. 앞의 모형을 한 바이트도 바꾸지 않고 일부만 더할 때 쓴다.
