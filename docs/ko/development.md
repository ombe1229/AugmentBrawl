# 개발 과정과 코드 구조

[English](../development.md) · **한국어**

[목차](README.md) · [기획 배경](design.md) · [패치 이력](patches.md) · [배포 절차](release.md)

## 어떻게 만들었나

1. **기획을 규칙으로 옮겼다.** 동일한 장비로 시작해 매 라운드 조합이 달라지는 흐름을 먼저 정했다. 액티브는 두 슬롯으로 제한했다. 보유 여부, 등급, 후보 교체, 조합 가능 여부를 카드 ID와 별도로 판정하도록 했다.
2. **한 경기의 상태를 분리했다.** 참가 인원에 따른 맵 크기, 점수, 부활, 동점 연장전, 동시 탈락을 서버 화면 없이 시험할 수 있도록 순수 Java로 작성했다. Paper 이벤트를 받는 코드와 월드를 조작하는 코드는 경계 밖에 두었다.
3. **90장으로 첫 플레이를 열었다.** 각 카드의 수치와 설명은 하나의 정의에서 읽는다. 로컬 Paper에서 실제 입력을 시험하며 무제한 화살, 귀환 경로, 월드보더, 타격 소리, 하트와 피해 잔상을 순차적으로 손봤다.
4. **혼자 하기 어려운 검증을 더했다.** 아군 블록 보호, 적에게 보이는 장판, 시전자 전용 화면은 한 사람의 결과만으로 판단하기 어려웠다. 격리된 Paper 서버에 역할이 다른 클라이언트를 연결하고 수신한 패킷과 피해 결과를 나눠 비교했다.
5. **원거리 네 장을 추가하고 조합을 재검토했다.** 한 발이 분산·귀환·폭발하는 경우 적중 횟수와 피해 한도를 구분했다. 사거리와 공속의 교환 관계를 추가하고 발사자만의 조준선 문제를 해결했다. 현재 카드는 94종이다.

## 입력에서 화면까지

```text
명령어와 메뉴 ──→ Lobby / Settings ──→ Game ──→ Draft / Loadout
사용자 입력 ────→ Inputs / Kit ─────→ Battle
                                      ├─ Motion / Flights / ArrowRain / Fields
                                      └─ Combat → Defenses / OnHit
                                                   ↓
                  PaperArena ←─────────────── Arena 인터페이스
                    ├─ Terrain / GroundEffects / TerrainLedger
                    ├─ Visuals / Effects / EffectAudience / ShotSight
                    └─ Hud / HealthBars / CooldownHud
```

기본 패키지는 [moe.vespera.augmentbrawl](../../src/main/java/moe/vespera/augmentbrawl/)이고 [core](../../src/main/java/moe/vespera/augmentbrawl/core/)는 경기 규칙을 담는다. 예를 들어 기관총은 활을 당긴 틱을 `Flights.holdBow`에 전달한다. `Volley`가 한 번의 발사에서 생긴 여러 탄의 대상별 기록을 공유한다. `Combat`이 방어와 실제 체력 감소를 결정한 뒤 `PaperArena`가 발사자 정보를 포함한 연출 요청을 보낸다. `EffectAudience`는 받을 사람마다 필터와 전송량을 적용한다.

## 유지해야 할 규칙

| 영역 | 구현의 이유 | 변경 후 꼭 확인할 것 |
| --- | --- | --- |
| 경기 진행 | `Game`이 시작할 때 `Rules`와 `Tuning`을 복사한다. 한 판 안에서 판정값이 흔들리지 않는다. | 마지막 라운드 동점, 동시 탈락, 중도 퇴장, 연습 분리 |
| 연쇄 발동 | `Path`가 한 원인에서 분기한 현재 경로의 플레이어·증강 쌍을 기록한다. `Battle.react`는 반응을 큐에 넣어 순서대로 처리한다. | 자기 효과 재귀는 차단하고, 다른 사람의 같은 증강과 새 공격은 허용 |
| 여러 탄 | `Volley`의 발사·귀환·폭발 기록과 대상별 횟수는 구분된다. | P11·P25·P31·P32 조합에서 손을 뗄 때 중복 발사, 이중 폭발, 과다 피해 방지 |
| 블록 | 겹친 지형의 원래 상태와 만료를 추적한다. 적에게는 실제 꿀·덤불, 아군에게는 이동을 방해하지 않는 표시를 보낸다. | 효과 만료 순서를 뒤집어도 복원되고 시전자·아군 점프가 보존되는지 확인 |
| 쿨타임 | `Cooldown`이 전투 엔진의 실제 기한과 준비 조건을 읽는다. | 동일 대상과 다른 대상, 부활·다음 전투 대기, 팩 거절 후 표시 |
| 조준선 | `ShotSight`가 점과 선분을 검사한다. 필터는 자기 발사 연출을 그리는 동안만 적용한다. | 같은 좌표의 두 사람, 뒤돌기, 수직 사격, 소환수, 상대 공격, 경고 표시 |
| 종료 | `PlayerState`가 플레이 전 상태를 저장하고 `AugmentBrawl.stop`이 전장과 UI를 정리한다. | 정상 종료와 예외 중단 모두에서 장비·위치·속성 복원 |

## 저장과 복구

한 서버에서 한 판을 운영하므로 외부 DB나 Redis는 사용하지 않는다. `plugins/AugmentBrawl/`의 `config.yml`과 `augments.yml`은 규칙과 카드 값, 프리셋은 대기실 조합, `results/`는 정상 완료한 판의 결과를 담는다. `Reports`가 경기 결과와 통계를 JSON으로 저장한다. 실제 참가자 정보가 담긴 파일은 소스나 릴리즈에 포함하지 않는다.

전용 월드는 `arena-id`와 월드 소유 표식을 대조한다. 원래 플레이어 상태는 플레이어 영속 데이터에 저장한다. 저장된 상태 복원과 경기 재개는 구별한다. 재시작하면 진행하던 경기는 끝난다. 다른 서버로 옮길 때는 플레이어 데이터, 월드, 플러그인 설정을 세트로 백업한다.

## 새 증강을 추가하는 순서

1. [Augment.java](../../src/main/java/moe/vespera/augmentbrawl/core/Augment.java)에 고유 ID, 분류, 기본 수치, 설명을 추가한다. 기존 ID는 다른 카드에 재사용하지 않는다.
2. [Tuning.java](../../src/main/java/moe/vespera/augmentbrawl/core/Tuning.java)에서 수치 범위와 단위를 확인한다. [Settings.java](../../src/main/java/moe/vespera/augmentbrawl/Settings.java)에서 기존 서버의 누락 필드를 채워야 하는지 검토한다. 기존 관리자가 수정한 값은 보존한다.
3. 조건을 검사할 위치를 정한다. 이동은 `Motion`, 타격은 `Combat`과 `OnHit`, 투사체는 `Flights`, 장판은 `Fields`에서 시작한다. 새 연쇄 효과는 원인 경로와 소유자를 전달한다.
4. 쿨타임 기한, 대상별 예외, 죽음·라운드 전환 시 초기화 범위를 확인한다. `Cooldown`, `CooldownHud`, 도감과 아이콘을 함께 확인한다. [아이콘 생성 코드](../../src/icons/java/)가 팩과 미리보기를 만든다.
5. 테스트, 버전, 패치 내역을 갱신한다. `./gradlew writeReference`로 표를 만들고 아이콘이 바뀌면 `build/icons/icons.png`를 `docs/images/augments.png`에 반영한다.
6. 아래 검증을 마치고 [릴리즈 절차](release.md)를 따른다. 개인 서버 주소, 월드, SSH 키, 플레이어 기록은 포함하지 않는다.

## 기여자와 코딩 에이전트의 문서 작성

영문 Conventional Commits 형식을 사용한다. 예를 들어 `fix(combat): prevent duplicate return hits`로 작성한다. 영문은 `README.md`와 `docs/*.md`, 한국어는 `README.ko.md`와 `docs/ko/*.md`에 각각 유지한다.

[영문 설명](../../tools/reference-en.txt)에 `ID|이름|효과` 형식으로 작성하고 `{cd}`처럼 수치 키를 넣는다. 설정은 `열거형 이름|표시 이름` 뒤에 선택지를 순서대로 붙인다. [생성기](../../tools/Reference.java)가 실제 게임 기본값으로 두 표를 함께 만든다.

## 빌드와 검증

```sh
./gradlew test --tests '*RangedTest' --tests '*ShotSightTest' --tests '*EffectsTest'
./gradlew clean build
python3 -m unittest discover -s deploy/tests
python3 -m deploy.check_build
```

| 검증 | 확인하는 범위 |
| --- | --- |
| [core 테스트](../../src/test/java/moe/vespera/augmentbrawl/core/) | 추첨, 조합, 성장, 전투, 연장전, 쿨타임, 거리·속도 계산 |
| [Paper와 연출 테스트](../../src/test/java/moe/vespera/augmentbrawl/) | MockBukkit 이벤트, 지형, 체력, 키 입력, 시야, 팩과 저장 복원 |
| `verifyReference` | 현재 카드·경기 설정과 공개 기본 수치표가 일치하는지 자동 검사 |
| [배포 테스트](../../deploy/tests/) | 잘못된 태그·손상된 파일 거부, 기동 실패 시 이전 JAR과 설정 복원, 같은 배포 재실행 |
| [수동 플레이](play.md#바로-시험할-조합) | 서버가 보낸 데이터가 실제 클라이언트에서 어떻게 보이고 들리는지 확인 |

1.8.2는 Java 테스트 254개를 통과했다. 실제 Paper의 세 클라이언트 비교는 별도 통합 실험이다. 위 단위 테스트만으로 해당 실험이나 사람의 시인성 평가까지 수행하지 않는다. 릴리즈 전에는 팩 허용·거부, 기본·간소화 표시, 가까운 시점과 관전자 시점을 각각 비교한다.
