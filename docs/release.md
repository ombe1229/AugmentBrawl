# Release and deployment

**English** · [한국어](ko/release.md)

[Guides](README.md) · [Workflow](../.github/workflows/release.yml) · [Receiver](../deploy/receiver.py) · [Actions runs](https://github.com/vespera-moe/AugmentBrawl/actions/workflows/release.yml)

## Triggers

| Event | Build and test | Production SSH |
| --- | --- | --- |
| Branch push, pull request or tag push | Yes | No |
| Save a draft or edit release text | No | No |
| Publish a prerelease | Yes | No |
| Publish a stable `X.Y.Z` GitHub Release | From the published tag | Only after verification |

**A changed build restarts the game server immediately, including while players are connected.** Active matches end. Allow time to notify players before publication. An identical installed JAR and pack skip the restart after health checks.

The workflow handles [published releases](https://docs.github.com/en/actions/reference/workflows-and-actions/events-that-trigger-workflows#release) and checks both draft and prerelease flags. The [production environment](https://docs.github.com/en/actions/how-tos/deploy/configure-and-manage-deployments/manage-environments) admits tags matching `*.*.*`. Review the tagged commit because it supplies the workflow.

## Publish a version

Since 1.8.3 the Gradle group is `moe.vespera`. The entry point is `moe.vespera.augmentbrawl.AugmentBrawl`. New builds must include this class. The receiver recognizes the legacy entry point for 1.8.2 retries. The plugin and data directory retain the name `AugmentBrawl`.

1. Update `build.gradle` and `src/main/resources/plugin.yml` together. Give changed JARs new versions. Document tuning and saved-YAML migrations in both editions of the [patch history](patches.md).
2. Check the generated tables and bundles. Exclude keys, server addresses, logs, live settings and player data.

```sh
./gradlew writeReference
./gradlew clean build
python3 -m unittest discover -s deploy/tests
python3 -m deploy.check_build
git diff --check
git status --short
```

3. Commit with a local GPG signature and an English Conventional Commit subject. Push the reviewed commit. Substitute the intended version for this example.

```sh
git tag -s 1.8.4 -m 'chore(release): publish 1.8.4'
git verify-tag 1.8.4
git push origin 1.8.4
```

4. In [New release](https://github.com/vespera-moe/AugmentBrawl/releases/new) select the signed tag. Use only the numeric version for both title and tag, e.g. `1.8.4`. Include installation notes and optionally the icon and source ZIPs. Leave JAR upload to Actions.
5. Publish with prerelease unchecked. Follow **Build and release** through build, attestation, upload, verification and deployment. Publication can precede deployment by several minutes.

## Verify a release

From 1.8.3 onward [GitHub Artifact Attestations](https://docs.github.com/en/actions/how-tos/secure-your-work/use-artifact-attestations/use-artifact-attestations) sign build provenance. Commits and tags use local GPG signatures. The private GPG key stays off GitHub.

Import the [public key](https://github.com/vespera-moe.gpg) after checking fingerprint `6927 C6E7 4B41 BCCF B1F8 3886 DAD1 A33D DD4A 9B0F`. Run these commands in a current clone with an authenticated [GitHub CLI](https://cli.github.com/manual/gh_attestation_verify). For later versions change both tag and filename.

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

- Only the attestation job has `id-token: write` and `attestations: write`. It signs the tested JAR’s SHA-256 digest with `actions/attest`.
- Only the upload job has `contents: write`. It accepts an existing asset only if the bytes match.
- The deploy job downloads the public JAR and checks the original digest, repository, tag, commit, workflow and GitHub-hosted runner. Any failure blocks SSH. Diagnose the issue before retrying failed jobs.
- Publishing and verification use the short-lived built-in token as `GH_TOKEN`.

For 1.8.2 download both the JAR and its original detached signature.

```sh
gpg --verify AugmentBrawl-1.8.2.jar.asc AugmentBrawl-1.8.2.jar
```

## Production layout

This optional deployment runs `augment-brawl` and `augment-brawl-icons` on Docker Swarm. Install the receiver only on the manager holding both services’ data.

| Location | Purpose |
| --- | --- |
| `ci/receiver.py` | Reviewed copy of `deploy/receiver.py` outside the game container |
| `ci/deploy.lock` and `ci/latest.json` | Concurrency lock and last successful publication time, commit and digest |
| `data/plugins/` and `data/server.properties` | Active plugin and settings |
| `packs/` | ZIP mounted read-only at `/icons.zip` by the file service |
| `backups/before-*/` | Previous JAR, `config.yml`, `augments.yml` and `server.properties` |

The dedicated SSH public key uses `restrict` and a forced receiver command. The receiver rejects arbitrary commands and paths. An operator installs reviewed receiver changes separately. Releases leave the receiver and SSH settings intact.

| Production secret | Use |
| --- | --- |
| `DEPLOY_HOST` | Private deployment address |
| `DEPLOY_USER` | Server login for the restricted key |
| `DEPLOY_KNOWN_HOSTS` | Host key verified through a trusted channel. Recheck the fingerprint on host changes. |
| `DEPLOY_SSH_KEY` | Repository-specific deployment key, separate from administrative keys |

The build job cannot access these secrets. Deployment downloads the published JAR without checking out source. The receiver checks size, SHA-256, version, plugin metadata and embedded pack. Review upstream changes before updating [pinned Actions](https://docs.github.com/en/actions/reference/security/secure-use#using-third-party-actions). To revoke access, remove the authorized key and discard the environment secrets.

## Restart and recovery

1. Check the running JAR, pack mount, hash, HTTP response and game port. Stop before replacement on invalid input or unhealthy service.
2. Shut down Paper cleanly and confirm world saving. Back up the previous JAR and settings. Maintain a separate full world backup.
3. Update the pack mount and `resource-pack-sha1` only when the pack changes. Start the new game service. Check startup logs, plugin readiness, pack download and server status.
4. On failure restore the prior JAR, settings and any changed pack mount. Confirm startup. Interrupted matches cannot resume.
5. Retry after fixing key or network problems. The receiver rejects older runs after a newer success. Roll back code in a new release. If logs request manual intervention, suspend deployments and inspect service state and backup files.

Use `/ab reload` in the lobby for tuning. For plugin code changes use a [clean Paper restart](https://docs.papermc.io/paper/reference/commands/#reload-alias-spigot-reload).
