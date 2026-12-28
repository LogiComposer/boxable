# Releasing boxable

Releases go to Artifactory: `https://maven.zoomdata.com/artifactory/ext/com/logi/composer/boxable/`.
Each version is published once and never overwritten.

## How releases are published today

`maven.zoomdata.com` resolves to a private address (`10.2.2.93`). Only machines on the company network or VPN can reach it.
GitHub-hosted runners cannot reach it, so every release is published from a developer machine with `scripts/release.sh`.
1.9.0 was published this way.

### Prerequisites
- You are on the company network or VPN.
- JDK 11+ and Maven 3.6.3+. The jar still targets Java 8.
- Git Bash on Windows, or any bash.
- `~/.m2/settings.xml` has a `<server>` with id `zoomdata-artifactory-libs` that can write to `ext`. To use a different id, set `ARTIFACTORY_SERVER_ID`.

### Steps (example: 1.9.1)

1. Make sure master builds, passes its tests and holds what you want to release.
2. Set the release version, then commit, tag and push:
   ```bash
   git switch master && git pull
   mvn versions:set -DnewVersion=1.9.1 -DgenerateBackupPoms=false
   git commit -am "Release 1.9.1"
   git tag -a 1.9.1 -m "Release 1.9.1"
   git push origin master 1.9.1
   ```
3. Dry run. It runs the checks and the full build with tests, and publishes nothing:
   ```bash
   scripts/release.sh --dry-run
   ```
   The script stops if:
   - you are not on `master`
   - the working tree has changes
   - local master differs from `origin/master`
   - the version is a SNAPSHOT
   - there is no tag `1.9.1` (or `v1.9.1`) at HEAD
   - the version already exists in Artifactory
4. Publish:
   ```bash
   scripts/release.sh
   ```
   The script rebuilds, then prints the target and the SHA-256 of each file. It publishes only if you type the version exactly. It uploads the jar, the sources jar and the pom, then downloads each one again and compares it byte for byte with the local build.
5. Bump master to the next snapshot:
   ```bash
   mvn versions:set -DnewVersion=1.9.2-SNAPSHOT -DgenerateBackupPoms=false
   git commit -am "Prepare 1.9.2-SNAPSHOT"
   git push origin master
   ```
6. Optional: create a GitHub Release for the tag (`gh release create 1.9.1 --verify-tag --generate-notes`).
   This also starts the Artifactory Release workflow, which fails at its Artifactory check (see below). That failure is expected and publishes nothing.
7. Update consumers, such as Composer's report-service, to the new version.

## GitHub workflow (blocked until there is a self-hosted runner)

`.github/workflows/artifactory-release.yml` runs the same checks in CI. It builds a tag on master and waits for approval in the `artifactory-release` environment. It then publishes the exact files it built.
It cannot work on GitHub-hosted runners, because they cannot reach Artifactory. On the 1.9.0 release it timed out at "Check version not already in Artifactory".

What is already set up:
- The `artifactory-release` environment exists. Its reviewers are `tulasiramthotaisw`, `srikanthinsight` and `rp-isw`, and self-approval is allowed.
- The environment runs only for tags `*.*.*` and `v*.*.*`, and for branch `master` (for manual runs).

What is missing:
- A self-hosted runner inside the company network. Then change `runs-on` in both jobs to its label.
- The environment secrets `ARTIFACTORY_USER` and `ARTIFACTORY_TOKEN`, from a deploy-only account that can write to `ext`.

Once both are in place, a release is: tag and push (step 2) → `gh release create <version>` → a reviewer approves the `publish` job.

The old `maven-publish.yml` (GitHub Packages) and `release-artifacts.yml` workflows are disabled in GitHub Actions. To turn one back on, run `gh workflow enable <file>`.
