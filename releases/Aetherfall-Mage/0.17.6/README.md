# 마법사 0.17.6

![시데라를 든 마법사](Images/Sidera.jpg)

Aetherfall 런처 0.17.6에 들어 있는 **마법사만** 따로 모은 폴더입니다. 다른 직업과 갑옷은 들어 있지 않습니다.

**이 폴더만으로는 게임이 되지 않습니다.** 마법사를 보관하거나 다른 모드에 합칠 때 쓰는 자료입니다.

## 들어 있는 것

| 폴더 | 내용 |
|---|---|
| `mod` | 0.17.6 모드 파일에서 그대로 꺼낸 마법사 파일. 폴더 구조도 모드 안과 같습니다. |
| `source` | 자바 소스 |
| `staff` | 지팡이 시데라의 블렌더 원본(`Sidera.blend`)과 게임용 모델(`sidera_models.bin`) |
| `text` | 마법사 이름과 소리 등록에 필요한 줄만 뽑은 것 |

- `source`에서 `TrioMage`, `Sidera`, `StaffInput`, `MagePanelMixin`, `lancer/Astral`은 원본 소스입니다. 나머지는 0.17.6 모드 파일을 다시 풀어낸 소스라 주석이 없고, 그대로 컴파일되는지는 확인하지 않았습니다.
- 마나, 쿨타임, 피해 같은 수치는 `mod/mage_rules.properties`에 있습니다.

## 마법과 조작

| 키 | 하는 일 |
|---|---|
| `V` 또는 허공에 우클릭 | 전투 모드 켜고 끄기 |
| `1` ~ `6` | 차원절개, 특이점, 천체병장, 허수보행, 차원문, 시간동결을 하나씩 바로 씁니다. |
| 마우스 뒤로 가기 버튼 | 누른 채 숫자를 최대 네 개까지 누르고 놓으면 하나로 이어진 주문이 나갑니다. |
| `7` | 궁극기 창세 이전. 모험 레벨 30에 2차 전직한 뒤, 50점을 모으면 쓸 수 있습니다. |
| 좌클릭 | 차원절개 |
| 우클릭 | 누르던 주문 취소 |
| `K` | 아직 쓰지 않은 주문 추천 켜고 끄기 |
| `J` | 마법사 능력치 |

## 다른 모드에 합칠 때

- 마법사 코드는 Aetherfall 0.17.6의 공용 코드(`Aetherfall`, `Combat`, `Armory`, `Four`, `GrimoireScreen` 등)와 `lancer` 묶음의 그리기 코드(`Client`, `Gl`, `Show`, `SkillBook`, `WardView`)를 불러 씁니다. 여기에는 넣지 않았습니다.
- 믹스인은 `yj.aetherfall.mix.GenesisCommands`, `yj.aetherfall.hook.SpellKeys`, `trio.mix.StaffInput`, `trio.mix.MagePanelMixin` 네 개를 등록해야 합니다.
- `staff/sidera_models.bin`은 여러 직업 모델이 섞인 `assets/lancer/models.bin`에서 지팡이 모델 세 개(`sidera`, `polaris`, `zodiac`)만 같은 형식으로 꺼낸 것입니다.
- Minecraft 26.2, Fabric Loader 0.20.1 이상, Java 25 기준입니다.

## 라이선스

All Rights Reserved (YJ). 외부 자료의 라이선스는 `mod/META-INF/THIRD_PARTY_NOTICES.txt`에 있습니다.
