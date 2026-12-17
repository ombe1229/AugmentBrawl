# 릴리즈와 자동 배포

[English](../release.md) · **한국어**

[목차](README.md) · [워크플로](../../.github/workflows/release.yml) · [배포 수신기](../../deploy/receiver.py) · [Actions 실행 기록](https://github.com/vespera-moe/AugmentBrawl/actions/workflows/release.yml)

## 무엇이 서버를 바꾸나

| GitHub 동작 | 빌드·테스트 | 운영 SSH |
| --- | --- | --- |
| 브랜치에 push, PR 생성·갱신, 태그 push | 실행 | 실행하지 않음 |
| 릴리즈 초안 저장, 게시물 본문 편집 | 해당 동작으로는 실행되지 않음 | 실행하지 않음 |
| 프리릴리즈 게시 | 실행 | 실행하지 않음 |
| `X.Y.Z` 정식 GitHub Release 게시 | 게시한 태그에서 실행 | 검증 성공 후 해당 JAR만 전달 |

**정식 릴리즈에 변경된 빌드가 있으면 접속자가 있어도 즉시 게임 서버를 재시작한다.** 진행 중인 경기는 종료된다. 게시하기 전에 플레이어에게 공지할 시간을 확보한다. 같은 JAR·팩이 이미 설치돼 있으면 상태 확인 후 재시작을 건너뛴다.

[GitHub의 release 이벤트](https://docs.github.com/en/actions/reference/workflows-and-actions/events-that-trigger-workflows#release) 중 `published`를 사용한다. 프리릴리즈도 이 이벤트를 보낼 수 있어 `draft`와 `prerelease` 두 값을 함께 확인한다. [배포 환경](https://docs.github.com/en/actions/how-tos/deploy/configure-and-manage-deployments/manage-environments)은 `production`이며 허용 태그 패턴은 `*.*.*`다. 태그가 가리키는 커밋의 워크플로가 실행되므로 신뢰하는 커밋에만 릴리즈 태그를 붙인다.

## 다음 버전 내기

1.8.3에서 Java 기본 패키지를 `moe.vespera.augmentbrawl`로 옮겼다. Gradle 그룹은 `moe.vespera`, 새 진입점은 `moe.vespera.augmentbrawl.AugmentBrawl`이다. 운영 수신기는 기존 1.8.2 재실행에 한해 이전 진입점도 인식한다. 새 빌드는 새 진입점과 해당 클래스 파일이 모두 필요하다. 플러그인 이름과 데이터 폴더는 `AugmentBrawl`로 유지한다.

1. `build.gradle`과 `src/main/resources/plugin.yml`의 버전을 함께 변경한다. 같은 버전의 JAR을 덮어쓰지 않는다. 수치 변경과 서버별 기존 YAML 처리 방법을 [패치 내역](patches.md)에 기록한다.
2. 아래 명령으로 표와 빌드를 확인한다. 공개할 파일에 키, 서버 주소, 로그, 실제 설정이나 플레이어 정보가 들어가지 않았는지 검토한다.
3. 변경분을 서명 커밋으로 올린다. 아래 태그는 다음 패치의 예시다. 실제 버전에 맞춰 변경한다.

```sh
./gradlew writeReference
./gradlew clean build
python3 -m unittest discover -s deploy/tests
python3 -m deploy.check_build
git diff --check
git status --short
```

```sh
git tag -s 1.8.4 -m 'chore(release): publish 1.8.4'
git verify-tag 1.8.4
git push origin 1.8.4
```

4. [새 릴리즈](https://github.com/vespera-moe/AugmentBrawl/releases/new)에서 서명한 태그를 선택한다. **태그와 제목은 숫자 버전만** 쓴다. 예를 들어 둘 다 `1.8.4`로 입력한다. 변경 내용과 설치 주의점을 작성하고 아이콘·소스 ZIP을 첨부할 수 있다. 플러그인 JAR은 Actions가 자동 첨부하므로 수동으로 올릴 필요가 없다.
5. 프리릴리즈 체크를 해제하고 정식 게시한다. Actions의 `Build and release`에서 빌드, 증명 발급, 파일 업로드, 검증과 배포가 차례로 성공했는지 확인한다. 게시 시점과 배포 완료 시점은 다르다.

## 릴리즈 JAR 검증

1.8.3부터 [GitHub Artifact Attestations](https://docs.github.com/en/actions/how-tos/secure-your-work/use-artifact-attestations/use-artifact-attestations)로 빌드 출처를 서명한다. 커밋과 태그는 계속 로컬 개인 GPG 키로 서명한다. GitHub에 GPG 비밀키를 저장하지 않는다.

아래 명령은 [GitHub CLI](https://cli.github.com/manual/gh_attestation_verify)를 사용한다. 로그인 후 이 저장소의 복제본에서 실행한다. 이후 버전은 태그와 JAR 이름을 함께 바꾼다. GPG 검증에는 [공개키](https://github.com/vespera-moe.gpg)가 필요하다. 주키 지문은 `6927 C6E7 4B41 BCCF B1F8 3886 DAD1 A33D DD4A 9B0F`이다.

```sh
git fetch origin tag 2.0.0
git verify-tag 2.0.0
git verify-commit '2.0.0^{commit}'
gh release download 2.0.0 -R vespera-moe/AugmentBrawl -p 'AugmentBrawl-2.0.0.jar'
gh attestation verify AugmentBrawl-2.0.0.jar -R vespera-moe/AugmentBrawl \
  --signer-workflow vespera-moe/AugmentBrawl/.github/workflows/release.yml \
  --source-ref refs/tags/2.0.0 --source-digest "$(git rev-parse '2.0.0^{commit}')" \
  --digest-alg sha256 --deny-self-hosted-runners
```

- 빌드가 통과하면 `actions/attest`가 해당 JAR의 SHA-256에 대한 출처 증명을 발급한다. 이 작업만 `id-token: write`와 `attestations: write`를 사용한다.
- 파일 게시 작업만 `contents: write`를 받는다. 동일한 이름의 JAR이 이미 있으면 내용이 완전히 일치할 때만 진행한다. 기존 파일을 덮어쓰지 않는다.
- 배포 작업이 공개 JAR을 다시 내려받아 최초 빌드 해시, 저장소, 태그, 커밋, 워크플로, GitHub 호스팅 러너를 확인한다. 증명 발급, 업로드, 검증 중 하나라도 실패하면 SSH 단계가 실행되지 않는다. 실패 원인을 확인한 후 같은 실행에서 실패한 작업을 재시도한다.
- `GH_TOKEN`은 게시와 검증 단계에서 GitHub가 제공한 단기 토큰을 사용한다. 별도의 개인 토큰을 등록할 필요가 없다.

1.8.2는 기존 JAR과 함께 제공된 `.jar.asc`를 사용한다. 두 파일을 내려받아 다음과 같이 검증한다.

```sh
gpg --verify AugmentBrawl-1.8.2.jar.asc AugmentBrawl-1.8.2.jar
```

## 운영 서버 구성

이 구성은 Docker Swarm의 `augment-brawl` 게임 서비스 하나와 `augment-brawl-icons` 파일 제공 서비스를 전제로 한다. 일반 설치에는 이 배포 구성이 필요하지 않다. 두 서비스의 데이터가 있는 관리 노드에서만 수신기를 실행한다.

| 위치 | 용도 |
| --- | --- |
| `ci/receiver.py` | 검토한 `deploy/receiver.py`의 운영 설치본. 게임 컨테이너 밖에 둔다. |
| `ci/deploy.lock`, `ci/latest.json` | 중복 실행 차단, 직전 성공 배포 시간과 커밋·해시 보관 |
| `data/plugins/`, `data/server.properties` | 현재 게임 플러그인 한 개와 운영 설정 |
| `packs/` | 아이콘 ZIP. 파일 서비스가 해당 파일을 `/icons.zip`에 읽기 전용으로 마운트한다. |
| `backups/before-*/` | 교체 전 JAR, `config.yml`, `augments.yml`, `server.properties` 보관 |

운영 SSH의 전용 공개키에는 `restrict`와 수신기만 허용하는 고정 `command`를 붙인다. 명령 문자열과 임의 경로를 실행하지 않는다. 수신 스크립트 자체를 변경할 때는 관리자가 검토한 파일을 별도로 설치한다. 릴리즈는 수신기나 원격 로그인 설정을 바꾸지 않는다.

| production 비밀값 | 취급 방법 |
| --- | --- |
| `DEPLOY_HOST` | SSH 접속 주소. 공개 파일에 넣지 않는다. |
| `DEPLOY_USER` | 명령이 제한된 전용 키로 접속하는 서버 계정 |
| `DEPLOY_KNOWN_HOSTS` | 신뢰하는 경로로 검증한 호스트 키 한 줄. 서버 변경 시 지문부터 재검증한다. |
| `DEPLOY_SSH_KEY` | 이 저장소의 배포 전용 개인키. 관리자용 키와 분리한다. |

빌드 잡은 위 비밀값에 접근하지 않는다. 배포 잡은 검증 대상인 릴리즈 JAR만 내려받고 소스 코드를 체크아웃하지 않는다. 서버는 길이 제한과 SHA-256, 버전, 플러그인 정보, 내장 팩을 확인한다. [고정 커밋으로 지정한 Actions](https://docs.github.com/en/actions/reference/security/secure-use#using-third-party-actions)를 갱신할 때는 출처와 새 커밋을 확인한다. 접근 권한을 회수할 때는 서버에서 전용 공개키를 제거하고 환경 비밀값도 폐기한다.

## 재시작과 실패 처리

1. 운영 JAR, 아이콘 마운트, 팩 해시, HTTP 응답과 게임 포트를 확인한다. 입력이 잘못됐거나 현재 서비스가 비정상이면 교체 전에 멈춘다.
2. 게임을 정상 종료하고 월드 저장 기록을 확인한다. 이전 JAR과 설정을 백업한 뒤 비교한다. 이 백업은 전체 월드 백업을 대체하지 않는다.
3. 팩이 달라졌을 때만 파일 서비스의 마운트와 `resource-pack-sha1`을 변경한다. 게임 서비스는 새 JAR로 시작한다. 기동 로그, 플러그인 준비, 팩 다운로드, 게임 상태 응답을 확인한다.
4. 교체 중 오류가 발생하면 이전 JAR과 설정, 필요할 때 이전 팩 마운트를 복구하고 재기동을 확인한다. 이미 종료된 경기는 재개되지 않는다.
5. 키나 네트워크 문제를 해결한 뒤 같은 실행을 다시 시도할 수 있다. 더 최근의 성공 릴리즈가 있으면 과거 실행을 거부한다. 코드 롤백은 이전 수정을 되돌린 새 버전으로 게시한다. 수동 점검이 필요하다는 로그가 뜨면 연속 배포를 멈추고 서비스 상태와 해당 백업을 확인한다.

수치만 조정할 때는 대기실에서 `/ab reload`를 쓴다. 실행 중인 플러그인 코드를 바꿀 때는 [Paper의 재시작 권고](https://docs.papermc.io/paper/reference/commands/#reload-alias-spigot-reload)에 따라 서버를 정상 종료하고 시작한다.
