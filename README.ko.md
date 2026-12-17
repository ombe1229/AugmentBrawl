# 증강 난투전 · AugmentBrawl

[English](README.md) · **한국어**

**Paper 1.21.11 · Java 21 · 2–16인 · 개인전과 팀전 · 1인 연습 지원**

같은 철검과 활을 들고 시작해 매 라운드 증강을 고르는 Minecraft PvP 플러그인입니다. 첫 판에는 되돌아오는 화살과 흡혈을, 다음 판에는 연속 점프와 착지 피해를 조합해 보세요. 한 경기에서 검, 투사체, 방어, 이동 효과를 자유롭게 섞을 수 있습니다.

[최신 정식 릴리즈](https://github.com/vespera-moe/AugmentBrawl/releases/latest) · [플레이 가이드](docs/ko/play.md) · [증강 99종과 설정 36개](docs/ko/reference.md) · [패치 내역](docs/ko/patches.md) · [개발 문서](docs/ko/README.md)

![직접 그린 실버 30종, 골드 34종, 프리즘 35종 아이콘](docs/images/augments.png)

## 바로 시작하기

1. [소스에서 빌드](#소스에서-빌드하기)한 `AugmentBrawl-2.0.0.jar` 또는 [정식 릴리즈](https://github.com/vespera-moe/AugmentBrawl/releases)의 JAR을 준비합니다. Paper를 끄고 기존 버전을 백업한 뒤 `plugins/`에 한 버전만 남깁니다.
2. Java 21로 서버를 시작하고 로그의 `증강 난투전 준비 완료`를 확인합니다. 데이터베이스나 별도 클라이언트 모드가 필요하지 않습니다. [선택 리소스팩](docs/ko/play.md#리소스팩)을 설정하면 전용 아이콘과 쿨타임 줄을 볼 수 있습니다.
3. 혼자라면 관리자가 `/ab practice`를 입력하고 카드를 하나 고릅니다. 전투가 시작된 뒤 `/ab give P11`로 되감는 활시위를 받아 활을 끝까지 당겨 보세요. 여럿이라면 모두 `/ab join`을 입력하고 호스트가 `/ab start`를 실행합니다.

## 한 경기의 흐름

S02 돌 주먹을 들고 완충 검으로 금 간 돌담을 치거나 P32 폭죽 전문가로 직격하면 한 칸이 부서집니다. 남은 구리 기둥에 P10 골목의 왕으로 적을 밀어붙이거나, 뚫린 틈으로 다음 화살을 쏘세요. 돌담은 라운드가 끝나면 복구됩니다.

기본값은 7라운드, 라운드당 90초입니다. 첫 라운드는 두 장, 이후에는 한 장씩 골라 최종적으로 여덟 장을 보유합니다. 매 선택마다 전원에게 같은 등급이 나오고 각자의 후보는 다릅니다. 같은 카드는 한 번만 보유할 수 있습니다.

| 무엇을 하고 싶나요? | 조작 |
| --- | --- |
| 카드 다시 뽑기 | 후보 아래 버튼을 칸마다 한 번씩 클릭 |
| 보유 증강 / 전체 도감 | `/ab list` / `/ab cards` |
| 첫 번째 / 두 번째 액티브 | 기본 키 `F` / `Shift+F` |
| 이펙트 간소화 / 효과음 조절 | `/ab fx` / `/ab sound 35` |
| 팀전 시작 준비 | 호스트가 `/ab set teams 2` 후 참가자가 `/ab team 1` 또는 `/ab team 2` |
| 경기 종료 | 호스트가 `/ab stop` |

처치 3점, 도움 1점으로 정규 순위를 정합니다. 공동 1위끼리는 부활이 없는 연장전에서 좁아지는 월드보더 안의 마지막 생존 팀을 가립니다.

## 소스에서 빌드하기

JDK 21과 Python 3.11 이상을 사용합니다. Windows에서는 `./gradlew` 대신 `gradlew.bat`을 실행합니다.

```sh
./gradlew clean build
python3 -m unittest discover -s deploy/tests
python3 -m deploy.check_build
```

플러그인은 `build/libs/`에, 전용 팩과 빌드 가능한 소스 ZIP은 `build/distributions/`에 생성됩니다. 게임 서버에서는 JAR만 실행합니다. [개발 과정과 코드 구조](docs/ko/development.md), [수치 변경 절차](docs/ko/balance.md), [릴리즈와 자동 배포](docs/ko/release.md)를 참고하세요.

이 프로젝트는 독립적으로 만든 미니게임입니다. 공식 Minecraft 제품이 아니며 Mojang이나 Microsoft의 승인을 받지 않았습니다.
