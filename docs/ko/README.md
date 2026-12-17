# 증강 난투전 문서

[English](../README.md) · **한국어**

[저장소 홈](../../README.ko.md) · [릴리즈](https://github.com/vespera-moe/AugmentBrawl/releases)

| 하려는 일 | 먼저 볼 문서 | 확인할 내용 |
| --- | --- | --- |
| 게임의 방향 이해 | [기획 배경](design.md) | 직업을 없앤 이유, 공통 등급과 개인 후보, 성장과 역전 구조 |
| 참가와 운영 | [플레이 가이드](play.md) | 설치, 아이콘 팩, 명령어, 팀, 연습 조합, 권한 |
| 카드 이름이나 수치 찾기 | [기본 수치표](reference.md) | [실버](reference.md#실버) · [골드](reference.md#골드) · [프리즘](reference.md#프리즘) · [경기 설정](reference.md#경기-설정) |
| 밸런스 조정 | [계산과 변경 절차](balance.md) | 사거리와 공속의 관계, 피해와 회복, 설정 범위 및 마이그레이션 |
| 이전 버전과 비교 | [패치 내역](patches.md) | 1.0.0부터 현재까지 조정 전후 수치, 문제와 검증 결과 |
| 기능 개발 | [개발 과정](development.md) | 실제로 만든 순서, 이벤트 흐름, 새 증강 추가, 테스트와 한계 |
| 배포와 복구 | [릴리즈 운영](release.md) | 정식 게시 조건, 키 분리, 교체와 롤백, 점검 순서 |

### 처음 코드를 읽을 때

[게임 진행](../../src/main/java/moe/vespera/augmentbrawl/core/Game.java)에서 한 라운드를 따라간 뒤 [후보 추첨](../../src/main/java/moe/vespera/augmentbrawl/core/Draft.java)과 [피해 처리](../../src/main/java/moe/vespera/augmentbrawl/core/Combat.java)를 읽으면 전체 흐름을 파악할 수 있다. 예를 들어 기관총의 연사 간격은 [증강 정의](../../src/main/java/moe/vespera/augmentbrawl/core/Augment.java), 발사 시점은 [투사체 처리](../../src/main/java/moe/vespera/augmentbrawl/core/Flights.java), 중복 발사 검증은 [원거리 테스트](../../src/test/java/moe/vespera/augmentbrawl/core/RangedTest.java)에 있다.

문서의 수치는 배포본의 초기값이다. 이미 운영 중인 서버에서 실제로 쓰는 값은 해당 서버의 YAML과 대기실 설정에서 확인한다.
